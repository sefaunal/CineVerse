import { defineConfig, devices } from '@playwright/test'

/**
 * Çalışan bir kuruluma karşı koşar. Temiz bir kurulumu açıp kapatan komut: tests/e2e/run.sh
 *
 * E2E_BASE_URL, E2E_ADMIN_USERNAME, E2E_ADMIN_PASSWORD: sitenin adresi ve bir yönetici hesabı.
 * E2E_FRESH=1: katalog boş olmalı; değilse "boş katalog" testi atlanmaz, başarısız olur.
 */
export default defineConfig({
  testDir: 'tests/e2e',
  outputDir: 'node_modules/.cache/e2e-results',
  // Ana sayfa bütün katalogdan beslenir; testler aynı anda film ekleyip silerse birbirinin ekranını değiştirir.
  workers: 1,
  forbidOnly: !!process.env.CI,
  retries: 0,
  timeout: 30_000,
  expect: { timeout: 7_000 },
  reporter: [['list']],
  use: {
    ...devices['Desktop Chrome'],
    baseURL: process.env.E2E_BASE_URL ?? 'http://localhost:3000',
    viewport: { width: 1280, height: 800 },
    locale: 'tr-TR',
    contextOptions: { reducedMotion: 'reduce' },
    trace: 'off',
    screenshot: 'only-on-failure',
  },
  projects: [
    { name: 'fresh', testMatch: 'fresh.spec.ts' },
    { name: 'app', testIgnore: 'fresh.spec.ts', dependencies: ['fresh'] },
  ],
})
