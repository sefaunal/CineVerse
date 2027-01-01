import type { Page } from '@playwright/test'
import type { MovieDetail, Term } from '../../shared/types/api'
import { BLUE, CREAM, expect, expectBackground, GREEN, open, png, RED, test, unique } from './support/fixtures'

const rail = (page: Page) => page.getByRole('group', { name: /^Film rafı/ })
const genres = (page: Page) => page.getByRole('group', { name: 'Türe göre süz' })
const title = (page: Page) => page.getByRole('heading', { level: 1 })

test.describe('masaüstü sahnesi', () => {
  let genre: Term
  let red: MovieDetail
  let blue: MovieDetail
  let green: MovieDetail

  test.beforeEach(async ({ page, catalog }) => {
    genre = await catalog.genre()
    const genreIds = [genre.id]
    red = await catalog.movie({ title: `Kırmızı ${unique()}`, genreIds, rating: 8.4 }, png(RED, CREAM))
    blue = await catalog.movie({ title: `Mavi ${unique()}`, genreIds }, png(BLUE, CREAM))
    green = await catalog.movie({ title: `Yeşil ${unique()}`, genreIds }, png(GREEN, CREAM))
    expect(new Set([red, blue, green].map(movie => movie.theme.bg)).size, 'üç ayrı tema').toBe(3)
    await open(page, '/')
  })

  test('film seçilince ad, bağlantı ve renkler değişir', async ({ page }) => {
    await genres(page).getByRole('button', { name: genre.name }).click()
    await expect(rail(page).getByRole('button')).toHaveCount(3)
    await expect(title(page)).toHaveText(green.title)
    await expectBackground(page, green.theme.bg)

    await rail(page).getByRole('button', { name: red.title }).click()
    await expect(title(page)).toHaveText(red.title)
    await expect(rail(page).getByRole('button', { pressed: true })).toHaveAccessibleName(red.title)
    await expect(page.getByText('IMDb 8,4').filter({ visible: true })).toBeVisible()
    await expect(page.getByRole('link', { name: 'Filmi aç', exact: true })).toHaveAttribute('href', `/filmler/${red.id}`)
    await expectBackground(page, red.theme.bg)
  })

  test('raf ok tuşlarıyla gezilir', async ({ page }) => {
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

  test('tür süzgeci', async ({ page, catalog }) => {
    const other = await catalog.genre()
    const lonely = await catalog.movie({ genreIds: [other.id] })
    const empty = await catalog.genre()
    await open(page, '/')

    await genres(page).getByRole('button', { name: other.name }).click()
    await expect(rail(page).getByRole('button')).toHaveCount(1)
    await expect(title(page)).toHaveText(lonely.title)
    await expect(genres(page).getByRole('button', { pressed: true })).toHaveText(other.name)

    await genres(page).getByRole('button', { name: empty.name }).click()
    await expect(page.getByRole('status').filter({ hasText: 'Bu türde henüz film yok.' })).toBeVisible()
    await expect(title(page)).toHaveText(lonely.title)

    await genres(page).getByRole('button', { name: 'Hepsi' }).click()
    await expect(rail(page).getByRole('button', { name: green.title })).toBeVisible()
  })

  test('rastgele film, görünenden farklıdır ve rafta seçilir', async ({ page }) => {
    await genres(page).getByRole('button', { name: genre.name }).click()
    await expect(title(page)).toHaveText(green.title)
    await page.getByRole('button', { name: 'Bana bir film seç' }).click()
    await expect(title(page)).not.toHaveText(green.title)
    await expect(genres(page).getByRole('button', { name: 'Hepsi' })).toHaveAttribute('aria-pressed', 'true')
    await expect(rail(page).getByRole('button', { pressed: true })).toHaveAccessibleName(await title(page).innerText())
  })

  test('filmden geri dönünce seçim korunur', async ({ page }) => {
    await genres(page).getByRole('button', { name: genre.name }).click()
    await rail(page).getByRole('button', { name: blue.title }).click()
    await page.getByRole('link', { name: 'Filmi aç', exact: true }).click()
    await expect(page).toHaveURL(`/filmler/${blue.id}`)
    await page.goBack()
    await expect(rail(page).getByRole('button')).toHaveCount(3)
    await expect(title(page)).toHaveText(blue.title)
    await expectBackground(page, blue.theme.bg)
  })
})
