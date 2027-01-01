import { randomBytes } from 'node:crypto'

const HEADERS = {
  'x-content-type-options': 'nosniff',
  // YouTube oynatıcısı, kaynak adresi hiç gönderilmezse çalışmayı reddeder.
  'referrer-policy': 'strict-origin-when-cross-origin',
  'x-frame-options': 'DENY',
  'permissions-policy': 'camera=(), microphone=(), geolocation=(), payment=()',
}

function contentSecurityPolicy(nonce: string): string {
  return [
    `default-src 'self'`,
    `script-src 'self' 'nonce-${nonce}'`,
    // Film renkleri style özniteliğiyle verilir; öznitelikler nonce taşıyamaz.
    `style-src 'self' 'unsafe-inline'`,
    `img-src 'self' data: blob:`,
    `font-src 'self' data:`,
    `connect-src 'self'`,
    `frame-src https://www.youtube-nocookie.com https://player.vimeo.com`,
    `object-src 'none'`,
    `base-uri 'none'`,
    `form-action 'self'`,
    `frame-ancestors 'none'`,
  ].join('; ')
}

export default defineNitroPlugin((nitro) => {
  nitro.hooks.hook('request', (event) => {
    setResponseHeaders(event, HEADERS)
  })

  nitro.hooks.hook('beforeResponse', event => removeResponseHeader(event, 'x-powered-by'))

  nitro.hooks.hook('render:html', (html, { event }) => {
    setResponseHeader(event, 'cache-control', 'private, no-cache')
    if (import.meta.dev) {
      return
    }
    const nonce = randomBytes(16).toString('base64')
    // html.body bilerek dışarıda: orada kullanıcı içeriği var, betiklerin hepsi diğer bölümlerde.
    for (const part of ['head', 'bodyPrepend', 'bodyAppend'] as const) {
      html[part] = html[part].map(chunk => chunk.replace(/<script(?=[\s>])/g, `<script nonce="${nonce}"`))
    }
    setResponseHeader(event, 'content-security-policy', contentSecurityPolicy(nonce))
  })
})
