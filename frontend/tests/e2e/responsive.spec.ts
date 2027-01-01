import type { Page } from '@playwright/test'
import { BLUE, CREAM, expect, expectBackground, open, png, RED, test, unique } from './support/fixtures'

const menu = (page: Page) => page.getByRole('navigation', { name: 'Alt menü' })

test.describe('360 piksel', () => {
  test.use({ viewport: { width: 360, height: 740 }, hasTouch: true, isMobile: true })

  const expectNoSideScroll = async (page: Page, where: string) => {
    const size = await page.evaluate(() => ({ content: document.documentElement.scrollWidth, screen: window.innerWidth }))
    expect.soft(size, where).toEqual({ content: 360, screen: 360 })
  }

  test('hiçbir sayfa yana kaymaz', async ({ page, catalog, accounts, admin, problems }) => {
    problems.expectConsole(/status of 404/)
    const word = 'Muvaffakiyetsizleştiricileştiriveremeyebileceklerimizden'
    const genre = await catalog.genre(`${word.slice(0, 50)} ${unique()}`)
    const actor = await catalog.actor(`${word} ${unique()}`)
    const movie = await catalog.movie({ title: `${word} ${unique()}`, description: word.repeat(4), genreIds: [genre.id], actorIds: [actor.id] })
    await admin.api.comment(movie.id, `https://example.com/${'a'.repeat(70)}`)

    const visit = async (...paths: string[]) => {
      for (const path of paths) {
        await open(page, path)
        await expectNoSideScroll(page, path)
      }
    }
    await visit('/', '/filmler', `/filmler?ara=${'x'.repeat(100)}`, `/filmler/${movie.id}`, '/oyuncular', `/oyuncular/${actor.id}`, '/giris', '/kayit', '/yok')
    await accounts.asAdmin(page)
    await visit('/hesap', '/yonetim/filmler', '/yonetim/oyuncular', '/yonetim/turler', '/yonetim/diller', '/yonetim/uyeler')
    await open(page, '/yonetim/filmler')
    await page.getByRole('button', { name: movie.title }).click()
    await expect(page.getByRole('region', { name: 'Film düzenle' })).toBeVisible()
    await expectNoSideScroll(page, 'film düzenleme')
  })

  test('ana sayfa kaydırılan kartlardır', async ({ page, catalog }) => {
    const older = await catalog.movie({ title: `Mavi ${unique()}` }, png(BLUE, CREAM))
    const newer = await catalog.movie({ title: `Kırmızı ${unique()}` }, png(RED, CREAM))
    await open(page, '/')
    const cards = page.getByRole('group', { name: 'Filmler, yana kaydır' })
    const card = (title: string) => cards.getByRole('region', { name: title })
    await expect(card(newer.title)).toBeInViewport({ ratio: 0.9 })
    await expectBackground(page, newer.theme.bg)

    await cards.evaluate(element => element.scrollTo({ left: element.clientWidth, behavior: 'instant' }))
    await expect(card(older.title)).toBeInViewport({ ratio: 0.9 })
    await expectBackground(page, older.theme.bg)

    await card(older.title).getByRole('link', { name: 'Filmi aç' }).click()
    await expect(page).toHaveURL(`/filmler/${older.id}`)
    await page.goBack()
    await expect(card(older.title)).toBeInViewport({ ratio: 0.9 })
    await card(older.title).getByRole('button', { name: 'Bana bir film seç' }).click()
    await expect(card(older.title)).not.toBeInViewport({ ratio: 0.5 })
  })

  test('alt menü', async ({ page, catalog, accounts }) => {
    await catalog.movie()
    const member = await accounts.asMember(page)
    await open(page, '/')
    await expect(menu(page).getByRole('link', { name: 'Filmler' })).toHaveAttribute('aria-current', 'page')
    await menu(page).getByRole('link', { name: 'Oyuncular' }).click()
    await expect(page).toHaveURL('/oyuncular')
    await expect(menu(page).getByRole('link', { name: 'Oyuncular' })).toHaveAttribute('aria-current', 'page')
    await menu(page).getByRole('link', { name: 'Hesap' }).click()
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(`Merhaba ${member.firstName}`)
    const search = menu(page).getByRole('button', { name: 'Ara' })
    await search.click()
    await expect(page.getByRole('searchbox', { name: 'Film, oyuncu veya tür' })).toBeFocused()
    await page.getByRole('dialog', { name: 'Arama' }).getByRole('button', { name: 'Kapat' }).click()
    await expect(search).toBeFocused()
  })
})

test('alt menü masaüstünde görünmez', async ({ page }) => {
  await open(page, '/filmler')
  await expect(menu(page)).toBeHidden()
  await expect(page.getByRole('navigation', { name: 'Ana menü' })).toBeVisible()
})
