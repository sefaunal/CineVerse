import tailwindcss from '@tailwindcss/vite'

export default defineNuxtConfig({
  compatibilityDate: '2026-12-01',
  telemetry: false,
  devtools: { enabled: false },
  modules: ['@nuxtjs/i18n'],
  i18n: {
    strategy: 'no_prefix',
    defaultLocale: 'en',
    locales: [
      { code: 'en', language: 'en', file: 'en.json' },
      { code: 'tr', language: 'tr', file: 'tr.json' },
    ],
    detectBrowserLanguage: { useCookie: true, cookieKey: 'cineverse_locale', fallbackLocale: 'en' },
    experimental: { typedOptionsAndMessages: 'default' },
  },
  components: [{ path: '~/components', pathPrefix: false }],
  css: [
    '@fontsource-variable/big-shoulders-display/index.css',
    '@fontsource-variable/instrument-sans/index.css',
    '~/assets/css/main.css',
  ],
  vite: { plugins: [tailwindcss()] },
  typescript: { strict: true },
  experimental: { viewTransition: true },
  runtimeConfig: {
    // NUXT_BACKEND_URL overrides this at runtime; it is not baked into the build.
    backendUrl: 'http://localhost:8080',
    // NUXT_TRUST_PROXY: true when a trusted reverse proxy in front writes X-Forwarded-For.
    trustProxy: false,
    public: {
      // NUXT_PUBLIC_SITE_URL: for absolute addresses in share cards. When empty, the address of the request is used.
      siteUrl: '',
    },
  },
  nitro: { compressPublicAssets: true },
  app: {
    head: {
      titleTemplate: '%s | CineVerse',
      link: [{ rel: 'icon', type: 'image/svg+xml', href: '/favicon.svg' }],
    },
  },
})
