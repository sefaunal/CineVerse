import tailwindcss from '@tailwindcss/vite'

export default defineNuxtConfig({
  compatibilityDate: '2026-12-01',
  telemetry: false,
  devtools: { enabled: false },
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
    // Çalışma anında NUXT_BACKEND_URL ile değişir; derlemeye gömülmez.
    backendUrl: 'http://localhost:8080',
    // NUXT_TRUST_PROXY: önde X-Forwarded-For yazan güvenilir bir ters vekil varsa true.
    trustProxy: false,
    public: {
      // NUXT_PUBLIC_SITE_URL: paylaşım kartlarındaki mutlak adresler için. Boşsa isteğin adresi kullanılır.
      siteUrl: '',
    },
  },
  nitro: { compressPublicAssets: true },
  app: {
    head: {
      htmlAttrs: { lang: 'tr' },
      titleTemplate: '%s | CineVerse',
      link: [{ rel: 'icon', type: 'image/svg+xml', href: '/favicon.svg' }],
    },
  },
})
