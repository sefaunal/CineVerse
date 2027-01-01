import type { MovieCard, Page } from '../../shared/types/api'
import { expect, open, test } from './support/fixtures'

test.beforeEach(async ({ admin }) => {
  const movies = await admin.api.get<Page<MovieCard>>('/movies')
  if (process.env.E2E_FRESH) {
    expect(movies.totalItems, 'kurulum temiz olmalı').toBe(0)
  }
  test.skip(movies.totalItems > 0, 'Katalog dolu; bu test yalnızca temiz kurulumda anlamlı')
})

test('ziyaretçi boş katalogda açıklama görür', async ({ page }) => {
  await open(page, '/')
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Perde birazdan açılıyor')
  await expect(page.getByText('Katalogda henüz film yok.')).toBeVisible()
  await expect(page.getByRole('link', { name: 'İlk filmi ekle' })).toHaveCount(0)

  await open(page, '/filmler')
  await expect(page.getByRole('main').getByRole('status')).toHaveText('Katalogda henüz film yok.')
})

test('yönetici boş katalogdan film eklemeye gider', async ({ page, accounts }) => {
  await accounts.asAdmin(page)
  await open(page, '/')
  await page.getByRole('link', { name: 'İlk filmi ekle' }).click()
  await expect(page.getByRole('region', { name: 'Film ekle' })).toBeFocused()
  await expect(page.getByRole('heading', { name: 'Yeni film' })).toBeVisible()
})
