import type { AddressInfo } from 'node:net'
import { createServer, request, type IncomingMessage, type RequestListener, type RequestOptions, type Server } from 'node:http'
import { afterAll, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest'
import { getCookie } from 'h3'
import { proxyToBackend } from '../../server/utils/backendProxy'

/** Two real HTTP servers: the proxy in front, and a backend that records what arrives. */
const config = { backendUrl: '', trustProxy: false }
let backend: Server
let proxy: Server
let answer: RequestListener
let seen: { url?: string, method?: string, headers: IncomingMessage['headers'], body: Buffer } | undefined

const listen = (server: Server) => new Promise<number>(resolve =>
  server.listen(0, '127.0.0.1', () => resolve((server.address() as AddressInfo).port)))

beforeAll(async () => {
  vi.stubGlobal('useRuntimeConfig', () => config)
  vi.stubGlobal('getCookie', getCookie)
  vi.stubGlobal('createError', (input: { statusCode: number }) => Object.assign(new Error('http'), input))
  backend = createServer(async (req, res) => {
    const chunks: Buffer[] = []
    for await (const chunk of req) {
      chunks.push(chunk as Buffer)
    }
    seen = { url: req.url, method: req.method, headers: req.headers, body: Buffer.concat(chunks) }
    answer(req, res)
  })
  config.backendUrl = `http://127.0.0.1:${await listen(backend)}`
  proxy = createServer((req, res) => {
    const prefix = req.url?.startsWith('/media') ? '/media/' : '/api/'
    proxyToBackend({ node: { req, res } } as never, prefix).catch((error: { statusCode?: number }) => {
      res.writeHead(error.statusCode ?? 500).end()
    })
  })
  await listen(proxy)
})

afterAll(() => {
  vi.unstubAllGlobals()
  backend.close()
  proxy.close()
})

beforeEach(() => {
  seen = undefined
  config.trustProxy = false
  answer = (_, res) => res.end('ok')
})

/** fetch normalizes addresses and forbids some headers; here the request is sent exactly as given. */
function call(path: string, options: RequestOptions = {}, body?: Buffer | string) {
  return new Promise<{ status: number, headers: IncomingMessage['headers'], rawHeaders: string[], body: string }>((resolve, reject) => {
    const req = request({ host: '127.0.0.1', port: (proxy.address() as AddressInfo).port, path, ...options }, async (res) => {
      let text = ''
      for await (const chunk of res) {
        text += chunk
      }
      resolve({ status: res.statusCode!, headers: res.headers, rawHeaders: res.rawHeaders, body: text })
    })
    req.on('error', reject)
    req.end(body)
  })
}

describe('client address', () => {
  const forged = { 'X-Forwarded-For': '6.6.6.6', 'X-Real-IP': '6.6.6.6', 'Forwarded': 'for=6.6.6.6', 'X-Forwarded-Proto': 'https', 'X-Forwarded-Prefix': '/x' }

  it('replaces everything a visitor claims with the address of the connection', async () => {
    await call('/api/v1/movies', { headers: forged })
    expect(seen!.headers['x-forwarded-for']).toBe('127.0.0.1')
    expect(JSON.stringify(seen!.headers)).not.toContain('6.6.6.6')
    expect(seen!.headers).not.toHaveProperty('x-forwarded-proto')
    expect(seen!.headers).not.toHaveProperty('x-forwarded-prefix')
  })

  it('behind a trusted proxy uses only the value that proxy appended', async () => {
    config.trustProxy = true
    await call('/api/v1/movies', { headers: { 'X-Forwarded-For': '6.6.6.6, 203.0.113.9' } })
    expect(seen!.headers['x-forwarded-for']).toBe('203.0.113.9')
  })

  it('takes the last value when the header is sent more than once', async () => {
    config.trustProxy = true
    await call('/api/v1/movies', { headers: { 'X-Forwarded-For': ['6.6.6.6', '203.0.113.9'] } })
    expect(seen!.headers['x-forwarded-for']).toBe('203.0.113.9')
  })

  it('falls back to the connection when the trusted proxy sent nothing', async () => {
    config.trustProxy = true
    await call('/api/v1/movies')
    expect(seen!.headers['x-forwarded-for']).toBe('127.0.0.1')
  })
})

describe('language', () => {
  it('is the one chosen on the site, whatever the browser prefers', async () => {
    await call('/api/v1/movies', { headers: { 'Cookie': 'A=1; cineverse_locale=tr', 'Accept-Language': 'en-US,en;q=0.9' } })
    expect(seen!.headers['accept-language']).toBe('tr')
  })

  it.each([undefined, 'cineverse_locale=de', 'cineverse_locale='])('is left to the browser with the cookie %j', async (cookie) => {
    await call('/api/v1/movies', { headers: { 'Accept-Language': 'tr-TR,tr;q=0.9', ...(cookie && { Cookie: cookie }) } })
    expect(seen!.headers['accept-language']).toBe('tr-TR,tr;q=0.9')
  })
})

describe('paths', () => {
  it('forwards method, path and query unchanged', async () => {
    await call('/api/v1/movies?q=%C3%A9t%C3%A9%20%26&page=0', { method: 'PUT' })
    expect(seen).toMatchObject({ method: 'PUT', url: '/api/v1/movies?q=%C3%A9t%C3%A9%20%26&page=0' })
  })

  it.each([
    '/api/../actuator/health', '/api/%2e%2e/actuator/health', '/api/v1/%2E%2E/../actuator/health', '/media/../api/v1/movies',
    '/media/%2e%2e/actuator', '/api/..\\actuator',
  ])('does not let %s leave its prefix', async (path) => {
    expect((await call(path)).status).toBe(404)
    expect(seen).toBeUndefined()
  })

  it.each(['http://evil.example/api/v1/movies', '//evil.example/api/v1/movies'])('does not connect to the other host in %s', async (path) => {
    expect((await call(path)).status).toBe(404)
    expect(seen).toBeUndefined()
  })
})

describe('messages', () => {
  it('keeps several Set-Cookie headers apart', async () => {
    answer = (_, res) => {
      res.setHeader('Set-Cookie', ['A=1; Path=/; HttpOnly', 'B=2; Expires=Wed, 21 Oct 2099 07:28:00 GMT'])
      res.end()
    }
    expect((await call('/api/v1/auth/login')).headers['set-cookie'])
      .toEqual(['A=1; Path=/; HttpOnly', 'B=2; Expires=Wed, 21 Oct 2099 07:28:00 GMT'])
  })

  it('passes cookies, CSRF token and binary bodies through', async () => {
    const body = Buffer.from(Array.from({ length: 100_000 }, (_, i) => i % 256))
    await call('/api/v1/me/avatar', { method: 'PUT', headers: { 'Cookie': 'A=1; B=2', 'X-XSRF-TOKEN': 't', 'Content-Type': 'image/png' } }, body)
    expect(seen!.headers).toMatchObject({ 'cookie': 'A=1; B=2', 'x-xsrf-token': 't', 'content-type': 'image/png' })
    expect(seen!.body.equals(body)).toBe(true)
  })

  it('passes status, headers and error bodies back', async () => {
    answer = (_, res) => res.writeHead(429, { 'Content-Type': 'application/problem+json', 'Retry-After': '60' }).end('{"status":429}')
    const response = await call('/api/v1/auth/login', { method: 'POST' })
    expect(response).toMatchObject({ status: 429, body: '{"status":429}' })
    expect(response.headers).toMatchObject({ 'content-type': 'application/problem+json', 'retry-after': '60' })
  })

  it('does not forward connection level headers', async () => {
    await call('/api/v1/movies', { headers: { 'Connection': 'keep-alive', 'Keep-Alive': 'timeout=5', 'TE': 'trailers', 'Proxy-Authorization': 'x' } })
    for (const name of ['keep-alive', 'te', 'proxy-authorization']) {
      expect(seen!.headers).not.toHaveProperty(name)
    }
  })

  it('answers with a readable problem when the backend is down', async () => {
    const original = config.backendUrl
    const unused = createServer()
    const port = await listen(unused)
    await new Promise(resolve => unused.close(resolve))
    config.backendUrl = `http://127.0.0.1:${port}`
    try {
      const response = await call('/api/v1/movies')
      expect(response.status).toBe(502)
      expect(response.headers['content-type']).toContain('application/problem+json')
      expect(JSON.parse(response.body)).toMatchObject({ status: 502, detail: expect.any(String) })
      expect(response.body).not.toContain('ECONNREFUSED')
    }
    finally {
      config.backendUrl = original
    }
  })
})
