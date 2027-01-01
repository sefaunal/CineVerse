import { randomBytes } from 'node:crypto'

const HEADERS = {
  'x-content-type-options': 'nosniff',
  // The YouTube player refuses to work without any referrer.
  'referrer-policy': 'strict-origin-when-cross-origin',
  'x-frame-options': 'DENY',
  'permissions-policy': 'camera=(), microphone=(), geolocation=(), payment=()',
}

function contentSecurityPolicy(nonce: string): string {
  return [
    `default-src 'self'`,
    `script-src 'self' 'nonce-${nonce}'`,
    // Movie colours are set through style attributes, and attributes cannot carry a nonce.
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
    // app/plugins/csp.server.ts writes this nonce to the scripts of the application.
    event.context.cspNonce = randomBytes(16).toString('base64')
  })

  nitro.hooks.hook('beforeResponse', event => removeResponseHeader(event, 'x-powered-by'))

  nitro.hooks.hook('render:html', (_html, { event }) => {
    setResponseHeader(event, 'cache-control', 'private, no-cache')
    if (!import.meta.dev) {
      setResponseHeader(event, 'content-security-policy', contentSecurityPolicy(event.context.cspNonce))
    }
  })
})
