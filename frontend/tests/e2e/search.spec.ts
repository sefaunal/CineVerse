import type { Page } from '@playwright/test'
import { expect, open, test, unique } from './support/fixtures'

const dialog = (page: Page) => page.getByRole('dialog', { name: 'Search' })
const input = (page: Page) => dialog(page).getByRole('searchbox', { name: 'Movie, actor or genre' })
const movies = (page: Page) => dialog(page).getByRole('region', { name: 'Movies' }).getByRole('link')

test('finds by movie, actor and genre name', async ({ page, catalog }) => {
  const genre = await catalog.genre(`Thriller ${unique()}`)
  const actor = await catalog.actor(`Jane ${unique()}`)
  const movie = await catalog.movie({ title: `Long Road ${unique()}`, genreIds: [genre.id], actorIds: [actor.id] })
  await open(page, '/movies')
  await page.keyboard.press('/')
  await expect(input(page)).toBeFocused()
  await expect(input(page)).toHaveValue('')

  await input(page).fill(movie.title.slice(5).toUpperCase())
  await expect(dialog(page).getByText('Found 1 movie', { exact: true })).toBeVisible()
  await expect(movies(page)).toHaveCount(1)
  await expect(movies(page)).toContainText(movie.title)

  await input(page).fill(actor.name)
  await expect(movies(page).filter({ hasText: `Actor: ${actor.name}` })).toContainText(movie.title)
  await expect(dialog(page).getByRole('region', { name: 'Actors' }).getByRole('link', { name: actor.name })).toBeVisible()

  await input(page).fill(genre.name)
  await expect(movies(page).filter({ hasText: `Genre: ${genre.name}` })).toContainText(movie.title)

  await input(page).fill(`none-${unique()}`)
  await expect(dialog(page).getByText('No matches.', { exact: false })).toBeVisible()
  await expect(movies(page)).toHaveCount(0)

  await input(page).fill(movie.title)
  await expect(movies(page)).toHaveCount(1)
  await page.keyboard.press('Tab')
  await page.keyboard.press('Tab')
  await expect(movies(page)).toBeFocused()
  await page.keyboard.press('Enter')
  await expect(page).toHaveURL(`/movies/${movie.id}`)
  await expect(dialog(page)).toBeHidden()
})

test('focus stays in the dialog, Esc returns it to the opener', async ({ page, catalog }) => {
  const movie = await catalog.movie()
  await open(page, '/movies')
  const opener = page.getByRole('button', { name: 'Search movies, actors, genres' })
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

test('shortcuts', async ({ page, catalog }) => {
  await catalog.movie()
  await open(page, '/movies')
  const link = page.getByRole('navigation', { name: 'Main menu' }).getByRole('link', { name: 'Actors' })
  await link.focus()
  await page.keyboard.press('Control+k')
  await expect(input(page)).toBeFocused()
  await page.keyboard.press('Escape')
  await expect(link).toBeFocused()

  // While typing, "/" is just a character.
  await open(page, '/actors')
  const field = page.getByRole('searchbox', { name: 'Actor name' })
  await field.focus()
  await page.keyboard.press('/')
  await expect(field).toHaveValue('/')
  await expect(dialog(page)).toBeHidden()
})

test('reopening the dialog starts a new search', async ({ page, catalog }) => {
  const movie = await catalog.movie()
  await open(page, '/movies')
  await page.keyboard.press('/')
  await input(page).fill(movie.title)
  await expect(movies(page)).toHaveCount(1)
  await page.keyboard.press('Escape')
  await expect(dialog(page)).toBeHidden()
  await page.keyboard.press('/')
  await expect(input(page)).toHaveValue('')
  await expect(dialog(page).getByText('Latest movies')).toBeVisible()
})
