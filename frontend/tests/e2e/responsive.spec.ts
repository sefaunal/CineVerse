import type { Page } from '@playwright/test'
import { BLUE, CREAM, en, expect, expectPalette, open, png, preferenceCookie, RED, test, tr, unique } from './support/fixtures'

const menu = (page: Page) => page.getByRole('navigation', { name: 'Bottom menu' })

test.describe('360 pixels', () => {
  test.use({ viewport: { width: 360, height: 740 }, hasTouch: true, isMobile: true })

  const expectNoSideScroll = async (page: Page, where: string) => {
    const size = await page.evaluate(() => ({ content: document.documentElement.scrollWidth, screen: window.innerWidth }))
    expect.soft(size, where).toEqual({ content: 360, screen: 360 })
  }

  for (const language of ['en', 'tr'] as const) {
    test(`no page scrolls sideways in ${language}`, async ({ page, context, baseURL, catalog, accounts, admin, problems }) => {
      await context.addCookies([preferenceCookie(baseURL!, 'cineverse_locale', language)])
      const messages = { en, tr }[language]
      problems.expectConsole(/status of 404/)
      const word = 'Pneumonoultramicroscopicsilicovolcanoconiosisantidisestablish'
      const genre = await catalog.genre(`${word.slice(0, 50)} ${unique()}`)
      const actor = await catalog.actor(`${word} ${unique()}`)
      const movie = await catalog.movie({ title: `${word} ${unique()}`, description: word.repeat(4), genreIds: [genre.id], actorIds: [actor.id] })
      await admin.api.comment(movie.id, `https://example.com/${'a'.repeat(70)}`)

      const visit = async (...paths: string[]) => {
        for (const path of paths) {
          await open(page, path)
          await expectNoSideScroll(page, path)
          await expect(page.getByRole('button', { name: messages.preferences.title }), path).toBeVisible()
        }
      }
      await visit('/', '/movies', `/movies?q=${'x'.repeat(100)}`, `/movies/${movie.id}`, '/actors', `/actors/${actor.id}`, '/login', '/register', '/missing')
      await accounts.asAdmin(page)
      await visit('/account', '/admin/movies', '/admin/actors', '/admin/genres', '/admin/languages', '/admin/members')
      await open(page, '/admin/movies')
      await page.getByRole('button', { name: movie.title }).click()
      await expect(page.getByRole('region', { name: messages.adminMovies.edit })).toBeVisible()
      await expectNoSideScroll(page, 'movie editor')
      await page.getByRole('button', { name: messages.preferences.title }).click()
      await expect(page.getByRole('dialog')).toBeInViewport({ ratio: 1 })
      await expectNoSideScroll(page, 'preferences')
    })
  }

  test('the home page is a set of swipeable cards', async ({ page, catalog }) => {
    const older = await catalog.movie({ title: `Blue ${unique()}` }, png(BLUE, CREAM))
    const newer = await catalog.movie({ title: `Red ${unique()}` }, png(RED, CREAM))
    await open(page, '/')
    const cards = page.getByRole('group', { name: 'Movies, swipe sideways' })
    const card = (title: string) => cards.getByRole('region', { name: title })
    await expect(card(newer.title)).toBeInViewport({ ratio: 0.9 })
    await expectPalette(page, newer.theme)

    await cards.evaluate(element => element.scrollTo({ left: element.clientWidth, behavior: 'instant' }))
    await expect(card(older.title)).toBeInViewport({ ratio: 0.9 })
    await expectPalette(page, older.theme)

    await card(older.title).getByRole('link', { name: 'Open movie' }).click()
    await expect(page).toHaveURL(`/movies/${older.id}`)
    await page.goBack()
    await expect(card(older.title)).toBeInViewport({ ratio: 0.9 })
    await card(older.title).getByRole('button', { name: 'Pick a movie for me' }).click()
    await expect(card(older.title)).not.toBeInViewport({ ratio: 0.5 })
  })

  test('bottom menu', async ({ page, catalog, accounts }) => {
    await catalog.movie()
    const member = await accounts.asMember(page)
    await open(page, '/')
    await expect(menu(page).getByRole('link', { name: 'Movies' })).toHaveAttribute('aria-current', 'page')
    await menu(page).getByRole('link', { name: 'Actors' }).click()
    await expect(page).toHaveURL('/actors')
    await expect(menu(page).getByRole('link', { name: 'Actors' })).toHaveAttribute('aria-current', 'page')
    await menu(page).getByRole('link', { name: 'Account' }).click()
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(`Hello ${member.firstName}`)
    const search = menu(page).getByRole('button', { name: 'Search' })
    await search.click()
    await expect(page.getByRole('searchbox', { name: 'Movie, actor or genre' })).toBeFocused()
    await page.getByRole('dialog', { name: 'Search' }).getByRole('button', { name: 'Close' }).click()
    await expect(search).toBeFocused()
  })
})

test('the bottom menu is hidden on desktops', async ({ page }) => {
  await open(page, '/movies')
  await expect(menu(page)).toBeHidden()
  await expect(page.getByRole('navigation', { name: 'Main menu' })).toBeVisible()
})
