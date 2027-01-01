import type { Page } from '@playwright/test'
import type { MovieDetail, Term } from '../../shared/types/api'
import { BLUE, CREAM, expect, expectPalette, GREEN, open, png, RED, test, unique } from './support/fixtures'

const rail = (page: Page) => page.getByRole('group', { name: /^Movie rail/ })
const genres = (page: Page) => page.getByRole('group', { name: 'Filter by genre' })
const title = (page: Page) => page.getByRole('heading', { level: 1 })

test.describe('desktop stage', () => {
  let genre: Term
  let red: MovieDetail
  let blue: MovieDetail
  let green: MovieDetail

  test.beforeEach(async ({ page, catalog }) => {
    genre = await catalog.genre()
    const genreIds = [genre.id]
    red = await catalog.movie({ title: `Red ${unique()}`, genreIds, rating: 8.4 }, png(RED, CREAM))
    blue = await catalog.movie({ title: `Blue ${unique()}`, genreIds }, png(BLUE, CREAM))
    green = await catalog.movie({ title: `Green ${unique()}`, genreIds }, png(GREEN, CREAM))
    expect(new Set([red, blue, green].map(movie => movie.theme.light.bg)).size, 'three different themes').toBe(3)
    await open(page, '/')
  })

  test('selecting a movie changes title, link and colors', async ({ page }) => {
    await genres(page).getByRole('button', { name: genre.name }).click()
    await expect(rail(page).getByRole('button')).toHaveCount(3)
    await expect(title(page)).toHaveText(green.title)
    await expectPalette(page, green.theme)

    await rail(page).getByRole('button', { name: red.title }).click()
    await expect(title(page)).toHaveText(red.title)
    await expect(rail(page).getByRole('button', { pressed: true })).toHaveAccessibleName(red.title)
    await expect(page.getByText('IMDb 8.4').filter({ visible: true })).toBeVisible()
    await expect(page.getByRole('link', { name: 'Open movie', exact: true })).toHaveAttribute('href', `/movies/${red.id}`)
    await expectPalette(page, red.theme)
  })

  test('the rail works with arrow keys', async ({ page }) => {
    await genres(page).getByRole('button', { name: genre.name }).click()
    const button = (movie: MovieDetail) => rail(page).getByRole('button', { name: movie.title })
    await button(green).focus()
    await page.keyboard.press('ArrowRight')
    await expect(button(blue)).toBeFocused()
    await expect(title(page)).toHaveText(blue.title)
    await page.keyboard.press('End')
    await expect(button(red)).toBeFocused()
    await page.keyboard.press('ArrowRight')
    await expect(title(page)).toHaveText(red.title)
    await page.keyboard.press('Home')
    await expect(title(page)).toHaveText(green.title)
  })

  test('genre filter', async ({ page, catalog }) => {
    const other = await catalog.genre()
    const lonely = await catalog.movie({ genreIds: [other.id] })
    const empty = await catalog.genre()
    await open(page, '/')

    await genres(page).getByRole('button', { name: other.name }).click()
    await expect(rail(page).getByRole('button')).toHaveCount(1)
    await expect(title(page)).toHaveText(lonely.title)
    await expect(genres(page).getByRole('button', { pressed: true })).toHaveText(other.name)

    await genres(page).getByRole('button', { name: empty.name }).click()
    await expect(page.getByRole('status').filter({ hasText: 'There are no movies in this genre yet.' })).toBeVisible()
    await expect(title(page)).toHaveText(lonely.title)

    await genres(page).getByRole('button', { name: 'All', exact: true }).click()
    await expect(rail(page).getByRole('button', { name: green.title })).toBeVisible()
  })

  test('a random movie differs from the shown one and is selected in the rail', async ({ page }) => {
    await genres(page).getByRole('button', { name: genre.name }).click()
    await expect(title(page)).toHaveText(green.title)
    await page.getByRole('button', { name: 'Pick a movie for me' }).click()
    await expect(title(page)).not.toHaveText(green.title)
    await expect(genres(page).getByRole('button', { name: 'All', exact: true })).toHaveAttribute('aria-pressed', 'true')
    await expect(rail(page).getByRole('button', { pressed: true })).toHaveAccessibleName(await title(page).innerText())
  })

  test('coming back from a movie keeps the selection', async ({ page }) => {
    await genres(page).getByRole('button', { name: genre.name }).click()
    await rail(page).getByRole('button', { name: blue.title }).click()
    await page.getByRole('link', { name: 'Open movie', exact: true }).click()
    await expect(page).toHaveURL(`/movies/${blue.id}`)
    await page.goBack()
    await expect(rail(page).getByRole('button')).toHaveCount(3)
    await expect(title(page)).toHaveText(blue.title)
    await expectPalette(page, blue.theme)
  })
})
