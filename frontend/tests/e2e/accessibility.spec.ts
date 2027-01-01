import type { Page } from '@playwright/test'
import AxeBuilder from '@axe-core/playwright'
import { BLUE, CREAM, expect, open, png, RED, test } from './support/fixtures'

async function expectAccessible(page: Page, where: string) {
  const { violations } = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa']).analyze()
  expect.soft(violations.map(({ id, nodes }) => `${id}: ${nodes.map(node => `${node.target.join(' ')} ${node.failureSummary}`).join('\n')}`), where).toEqual([])
}

for (const [device, viewport] of [['masaüstü', { width: 1280, height: 800 }], ['telefon', { width: 390, height: 844 }]] as const) {
  test.describe(device, () => {
    test.use({ viewport })

    test('herkese açık sayfalar', async ({ page, catalog, admin, problems }) => {
      problems.expectConsole(/status of 404/)
      const actor = await catalog.actor(undefined, png(BLUE))
      const genreIds = [(await catalog.genre()).id]
      await catalog.movie({ genreIds }, png(BLUE, CREAM))
      const movie = await catalog.movie({ genreIds, actorIds: [actor.id], trailerUrl: 'https://vimeo.com/76979871' }, png(RED, CREAM))
      await admin.api.comment(movie.id, 'Güzel film.')
      for (const path of ['/', '/filmler', `/filmler/${movie.id}`, '/oyuncular', `/oyuncular/${actor.id}`, '/giris', '/kayit', '/yok']) {
        await open(page, path)
        await expectAccessible(page, path)
      }
      await open(page, '/filmler')
      await page.keyboard.press('/')
      await page.getByRole('searchbox', { name: 'Film, oyuncu veya tür' }).fill(actor.name)
      await expect(page.getByRole('dialog').getByRole('region', { name: 'Filmler' })).toBeVisible()
      await expectAccessible(page, 'arama')
    })

    test('hesap ve panel', async ({ page, catalog, accounts, problems }) => {
      problems.expectConsole(/status of 400/)
      const movie = await catalog.movie()
      await accounts.asAdmin(page)
      for (const path of ['/hesap', '/yonetim/filmler', '/yonetim/oyuncular', '/yonetim/turler', '/yonetim/uyeler']) {
        await open(page, path)
        await expectAccessible(page, path)
      }
      await open(page, '/yonetim/filmler')
      await page.getByRole('button', { name: movie.title }).click()
      await page.getByLabel('Film adı').fill('')
      await page.getByRole('button', { name: 'Kaydet' }).click()
      await expect(page.getByLabel('Film adı')).toHaveAttribute('aria-invalid', 'true')
      await expectAccessible(page, 'hatalı film formu')
      await page.getByRole('button', { name: 'Filmi sil' }).click()
      await expect(page.getByRole('alertdialog')).toBeVisible()
      await expectAccessible(page, 'onay penceresi')
    })
  })
}
