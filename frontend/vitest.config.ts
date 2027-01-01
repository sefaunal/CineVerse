import { defineConfig } from 'vitest/config'

// Only pure functions are tested here; Nuxt itself is not started.
export default defineConfig({
  test: { dir: 'tests/unit', environment: 'node' },
})
