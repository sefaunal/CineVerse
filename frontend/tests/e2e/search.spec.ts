import type { Page } from '@playwright/test'
import { expect, open, test, unique } from './support/fixtures'

const dialog = (page: Page) => page.getByRole('dialog', { name: 'Arama' })
const input = (page: Page) => dialog(page).getByRole('searchbox', { name: 'Film, oyuncu veya tür' })
const movies = (page: Page) => dialog(page).getByRole('region', { name: 'Filmler' }).getByRole('link')

test('film, oyuncu ve tür adıyla bulunur', async ({ page, catalog }) => {
  const genre = await catalog.genre(`Gerilim ${unique()}`)
  const actor = await catalog.actor(`Zeynep ${unique()}`)
  const movie = await catalog.movie({ title: `Uzak Yol ${unique()}`, genreIds: [genre.id], actorIds: [actor.id] })
  await open(page, '/filmler')
  await page.keyboard.press('/')
  await expect(input(page)).toBeFocused()
  await expect(input(page)).toHaveValue('')

  await input(page).fill(movie.title.slice(5).toUpperCase())
  await expect(dialog(page).getByText('1 film bulundu', { exact: true })).toBeVisible()
  await expect(movies(page)).toHaveCount(1)
  await expect(movies(page)).toContainText(movie.title)

  await input(page).fill(actor.name)
  await expect(movies(page).filter({ hasText: `Oyuncu: ${actor.name}` })).toContainText(movie.title)
  await expect(dialog(page).getByRole('region', { name: 'Oyuncular' }).getByRole('link', { name: actor.name })).toBeVisible()

  await input(page).fill(genre.name)
  await expect(movies(page).filter({ hasText: `Tür: ${genre.name}` })).toContainText(movie.title)

  await input(page).fill(`yok-${unique()}`)
  await expect(dialog(page).getByText('Eşleşen sonuç yok.', { exact: false })).toBeVisible()
  await expect(movies(page)).toHaveCount(0)

  await input(page).fill(movie.title)
  await expect(movies(page)).toHaveCount(1)
  await page.keyboard.press('Tab')
  await page.keyboard.press('Tab')
  await expect(movies(page)).toBeFocused()
  await page.keyboard.press('Enter')
  await expect(page).toHaveURL(`/filmler/${movie.id}`)
  await expect(dialog(page)).toBeHidden()
})

test('odak pencerede kalır, Esc açan yere döndürür', async ({ page, catalog }) => {
  const movie = await catalog.movie()
  await open(page, '/filmler')
  const opener = page.getByRole('button', { name: 'Film, oyuncu, tür ara' })
  await opener.focus()
  await page.keyboard.press('Enter')
  await input(page).fill(movie.title)
  await expect(movies(page)).toHaveCount(1)

  await page.keyboard.press('Shift+Tab')
  await expect(movies(page)).toBeFocused()
  await page.keyboard.press('Tab')
  await expect(input(page)).toBeFocused()
  for (let i = 0; i < 8; i++) {
    await page.keyboard.press('Tab')
    expect(await dialog(page).evaluate(element => element.contains(document.activeElement))).toBe(true)
  }

  await input(page).focus()
  await page.keyboard.press('Escape')
  await expect(dialog(page)).toBeHidden()
  await expect(opener).toBeFocused()
})

test('kısayollar', async ({ page, catalog }) => {
  await catalog.movie()
  await open(page, '/filmler')
  const link = page.getByRole('navigation', { name: 'Ana menü' }).getByRole('link', { name: 'Oyuncular' })
  await link.focus()
  await page.keyboard.press('Control+k')
  await expect(input(page)).toBeFocused()
  await page.keyboard.press('Escape')
  await expect(link).toBeFocused()

  // Yazı yazarken "/" yalnızca bir karakterdir.
  await open(page, '/oyuncular')
  const field = page.getByRole('searchbox', { name: 'Oyuncu adı' })
  await field.focus()
  await page.keyboard.press('/')
  await expect(field).toHaveValue('/')
  await expect(dialog(page)).toBeHidden()
})

test('pencere yeniden açılınca eski arama kalmaz', async ({ page, catalog }) => {
  const movie = await catalog.movie()
  await open(page, '/filmler')
  await page.keyboard.press('/')
  await input(page).fill(movie.title)
  await expect(movies(page)).toHaveCount(1)
  await page.keyboard.press('Escape')
  await expect(dialog(page)).toBeHidden()
  await page.keyboard.press('/')
  await expect(input(page)).toHaveValue('')
  await expect(dialog(page).getByText('Son eklenen filmler')).toBeVisible()
})
