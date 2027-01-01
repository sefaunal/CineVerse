import { defineConfig } from 'vitest/config'

// Yalnızca saf fonksiyonlar sınanır; Nuxt'ın kendisi ayağa kaldırılmaz.
export default defineConfig({
  test: { dir: 'tests/unit', environment: 'node' },
})
