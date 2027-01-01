import { defineConfig, devices } from '@playwright/test'

/**
 * Runs against a running installation. tests/e2e/run.sh starts a clean one and removes it afterwards.
 *
 * E2E_BASE_URL, E2E_ADMIN_USERNAME, E2E_ADMIN_PASSWORD: address of the site and an administrator account.
 * E2E_FRESH=1: the catalogue has to be empty; otherwise the "empty catalogue" tests fail instead of being skipped.
 */
export default defineConfig({
  testDir: 'tests/e2e',
  outputDir: 'node_modules/.cache/e2e-results',
  // The home page shows the whole catalogue; tests adding and deleting movies in parallel would change each other's screen.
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
    locale: 'en-US',
    contextOptions: { reducedMotion: 'reduce' },
    trace: 'off',
    screenshot: 'only-on-failure',
  },
  projects: [
    { name: 'fresh', testMatch: 'fresh.spec.ts' },
    { name: 'app', testIgnore: 'fresh.spec.ts', dependencies: ['fresh'] },
  ],
})
