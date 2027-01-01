import type { Page } from '@playwright/test'
import AxeBuilder from '@axe-core/playwright'
import { BLUE, CREAM, expect, open, png, RED, test } from './support/fixtures'

async function expectAccessible(page: Page, where: string) {
  const { violations } = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa']).analyze()
  expect.soft(violations.map(({ id, nodes }) => `${id}: ${nodes.map(node => `${node.target.join(' ')} ${node.failureSummary}`).join('\n')}`), where).toEqual([])
}

const COMBINATIONS = (['light', 'dark'] as const).flatMap(colorScheme => [
  { colorScheme, device: 'desktop', viewport: { width: 1280, height: 800 } },
  { colorScheme, device: 'phone', viewport: { width: 390, height: 844 } },
])

for (const { colorScheme, device, viewport } of COMBINATIONS) {
  test.describe(`${device}, ${colorScheme}`, () => {
    test.use({ viewport, colorScheme })

    test('public pages', async ({ page, catalog, admin, problems }) => {
      problems.expectConsole(/status of 404/)
      const actor = await catalog.actor(undefined, png(BLUE))
      const genreIds = [(await catalog.genre()).id]
      await catalog.movie({ genreIds }, png(BLUE, CREAM))
      const movie = await catalog.movie({ genreIds, actorIds: [actor.id], trailerUrl: 'https://vimeo.com/76979871' }, png(RED, CREAM))
      await admin.api.comment(movie.id, 'Nice movie.')
      for (const path of ['/', '/movies', `/movies/${movie.id}`, '/actors', `/actors/${actor.id}`, '/login', '/register', '/missing']) {
        await open(page, path)
        await expectAccessible(page, path)
      }
      await open(page, '/movies')
      await page.keyboard.press('/')
      await page.getByRole('searchbox', { name: 'Movie, actor or genre' }).fill(actor.name)
      await expect(page.getByRole('dialog').getByRole('region', { name: 'Movies' })).toBeVisible()
      await expectAccessible(page, 'search')
      await page.keyboard.press('Escape')
      await page.getByRole('button', { name: 'Language and appearance' }).click()
      await expect(page.getByRole('dialog', { name: 'Language and appearance' })).toBeVisible()
      await expectAccessible(page, 'preferences')
    })

    test('account and panel', async ({ page, catalog, accounts, problems }) => {
      problems.expectConsole(/status of 400/)
      const movie = await catalog.movie()
      await accounts.asAdmin(page)
      for (const path of ['/account', '/admin/movies', '/admin/actors', '/admin/genres', '/admin/members']) {
        await open(page, path)
        await expectAccessible(page, path)
      }
      await open(page, '/admin/movies')
      await page.getByRole('button', { name: movie.title }).click()
      await page.getByLabel('Title').fill('')
      await page.getByRole('button', { name: 'Save' }).click()
      await expect(page.getByLabel('Title')).toHaveAttribute('aria-invalid', 'true')
      await expectAccessible(page, 'movie form with errors')
      await page.getByRole('button', { name: 'Delete movie' }).click()
      await expect(page.getByRole('alertdialog')).toBeVisible()
      await expectAccessible(page, 'confirmation dialog')
    })
  })
}
