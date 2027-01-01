import type { H3Event } from 'h3'
import type { IncomingHttpHeaders, IncomingMessage, OutgoingHttpHeaders } from 'node:http'
import { request as httpRequest } from 'node:http'
import { request as httpsRequest } from 'node:https'
import { pipeline } from 'node:stream/promises'

const HOP_BY_HOP = new Set([
  'connection', 'keep-alive', 'proxy-authenticate', 'proxy-authorization', 'proxy-connection', 'te', 'trailer',
  'transfer-encoding', 'upgrade', 'expect',
])
const IDLE_TIMEOUT_MS = 60_000

/**
 * Önde güvenilen bir ters vekil varsa onun eklediği son değer, yoksa bağlantının kendi adresi. Listenin
 * önceki değerlerini istemci uydurmuş olabilir.
 */
function clientAddress(event: H3Event): string {
  const forwarded = event.node.req.headers['x-forwarded-for']
  const last = useRuntimeConfig(event).trustProxy ? String(forwarded ?? '').split(',').at(-1)?.trim() : ''
  return last || (event.node.req.socket.remoteAddress ?? '').replace(/^::ffff:/, '')
}

/** İstemcinin gönderdiği X-Forwarded-* ve Forwarded başlıkları atılır; yalnızca bilinen değerler yazılır. */
function requestHeaders(event: H3Event): OutgoingHttpHeaders {
  const incoming = event.node.req.headers
  const headers: OutgoingHttpHeaders = {}
  for (const [name, value] of Object.entries(incoming)) {
    if (value !== undefined && !HOP_BY_HOP.has(name) && name !== 'forwarded' && name !== 'host'
      && !name.startsWith('x-forwarded-') && name !== 'x-real-ip') {
      headers[name] = value
    }
  }
  if (incoming['transfer-encoding'] !== undefined) {
    headers['transfer-encoding'] = 'chunked'
  }
  headers['x-forwarded-for'] = clientAddress(event)
  if (incoming.host) {
    headers['x-forwarded-host'] = incoming.host
  }
  return headers
}

function responseHeaders(incoming: IncomingHttpHeaders): OutgoingHttpHeaders {
  return Object.fromEntries(Object.entries(incoming).filter(([name]) => !HOP_BY_HOP.has(name)))
}

/**
 * İsteği backend'e akıtarak iletir: gövde belleğe alınmaz, birden çok Set-Cookie ayrı ayrı korunur.
 *
 * @param prefix adres çözümlendikten sonra da bu önekte kalmalı; "/api/%2e%2e/actuator" dışarı çıkamaz
 */
export async function proxyToBackend(event: H3Event, prefix: '/api/' | '/media/'): Promise<void> {
  const base = new URL(useRuntimeConfig(event).backendUrl)
  const target = new URL(event.node.req.url ?? '/', base)
  if (target.origin !== base.origin || !target.pathname.startsWith(prefix)) {
    throw createError({ statusCode: 404 })
  }

  const { req, res } = event.node
  const send = target.protocol === 'https:' ? httpsRequest : httpRequest
  const upstream = send(target, { method: req.method, headers: requestHeaders(event), timeout: IDLE_TIMEOUT_MS })
  upstream.on('timeout', () => upstream.destroy(new Error('Backend zaman aşımı')))
  res.on('close', () => upstream.destroy())

  const answered = new Promise<IncomingMessage>((resolve, reject) => {
    upstream.once('response', resolve)
    upstream.once('error', reject)
  })
  // Backend gövdenin tamamını okumadan yanıt verebilir (ör. 413); o durumda yazma hatası yanıtı bozmamalı.
  pipeline(req, upstream).catch(() => {})

  let response: IncomingMessage
  try {
    response = await answered
  }
  catch {
    if (!res.headersSent && !res.destroyed) {
      res.writeHead(502, { 'content-type': 'application/problem+json; charset=utf-8', 'cache-control': 'no-store' })
      res.end(JSON.stringify({
        type: 'about:blank', title: 'Sunucuya ulaşılamıyor', status: 502,
        detail: 'Sunucuya şu anda ulaşılamıyor. Biraz sonra tekrar deneyin.',
      }))
    }
    return
  }
  res.writeHead(response.statusCode ?? 502, responseHeaders(response.headers))
  await pipeline(response, res).catch(() => res.destroy())
}
