import type { MovieCard, Page } from '../../shared/types/api'
import { expect, open, test } from './support/fixtures'

test.beforeEach(async ({ admin }) => {
  const movies = await admin.api.get<Page<MovieCard>>('/movies')
  if (process.env.E2E_FRESH) {
    expect(movies.totalItems, 'the installation has to be clean').toBe(0)
  }
  test.skip(movies.totalItems > 0, 'The catalogue has movies; this test needs a clean installation')
})

test('a visitor of an empty catalogue sees an explanation', async ({ page }) => {
  await open(page, '/')
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('The curtain is about to rise')
  await expect(page.getByText('There are no movies in the catalogue yet.')).toBeVisible()
  await expect(page.getByRole('link', { name: 'Add the first movie' })).toHaveCount(0)

  await open(page, '/movies')
  await expect(page.getByRole('main').getByRole('status')).toHaveText('There are no movies in the catalogue yet.')
})

test('the administrator of an empty catalogue is led to adding a movie', async ({ page, accounts }) => {
  await accounts.asAdmin(page)
  await open(page, '/')
  await page.getByRole('link', { name: 'Add the first movie' }).click()
  await expect(page.getByRole('region', { name: 'Add movie' })).toBeFocused()
  await expect(page.getByRole('heading', { name: 'New movie' })).toBeVisible()
})
