import type { Page } from '@playwright/test'
import { BLUE, CREAM, expect, expectBackground, open, PASSWORD, png, ready, test, unique } from './support/fixtures'

const tiles = (page: Page) => page.getByRole('main').getByRole('listitem').getByRole('link')
const summary = (page: Page) => page.getByRole('main').getByRole('status')

test('süzgeçler adreste durur', async ({ page, catalog }) => {
  const word = unique()
  const drama = await catalog.genre()
  const comedy = await catalog.genre()
  const shared = { languageIds: [(await catalog.language()).id] }
  await catalog.movie({ ...shared, title: `Beta ${word}`, genreIds: [drama.id], rating: 9, releaseDate: '2001-01-01' })
  await catalog.movie({ ...shared, title: `Alfa ${word}`, genreIds: [drama.id], rating: 5, releaseDate: '2010-01-01' })
  await catalog.movie({ ...shared, title: `Gama ${word}`, genreIds: [comedy.id], rating: 7, releaseDate: '1990-01-01' })
  const expectTitles = (...titles: string[]) => expect(tiles(page)).toHaveText(titles.map(title => new RegExp(`^\\s*${title} ${word}`)))

  await open(page, `/filmler?ara=${word}`)
  await expectTitles('Gama', 'Alfa', 'Beta')
  const sort = page.getByLabel('Sırala')
  await sort.selectOption('Ada göre')
  await expectTitles('Alfa', 'Beta', 'Gama')
  await expect(page).toHaveURL(`/filmler?ara=${word}&sirala=ad`)
  await sort.selectOption('IMDb puanı')
  await expectTitles('Beta', 'Gama', 'Alfa')
  await sort.selectOption('Yayın tarihi')
  await expectTitles('Alfa', 'Beta', 'Gama')

  await page.getByRole('navigation', { name: 'Türe göre süz' }).getByRole('link', { name: drama.name }).click()
  await expectTitles('Alfa', 'Beta')
  await expect(summary(page)).toContainText('2 film')
  expect(Object.fromEntries(new URL(page.url()).searchParams)).toEqual({ ara: word, tur: drama.id, sirala: 'tarih' })

  await page.reload()
  await ready(page)
  await expectTitles('Alfa', 'Beta')
  await expect(sort).toHaveValue('tarih')
  await page.goBack()
  await expectTitles('Alfa', 'Beta', 'Gama')
  await page.getByRole('link', { name: 'Aramayı temizle' }).click()
  await expect(page).toHaveURL('/filmler?sirala=tarih')
})

test('liste yenilenemezse sayfa ayakta kalır ve sonra toparlanır', async ({ page, catalog, problems }) => {
  problems.expectConsole(/status of 503/)
  const word = unique()
  await catalog.movie({ title: `Alfa ${word}` })
  await catalog.movie({ title: `Beta ${word}` })
  await open(page, `/filmler?ara=${word}`)
  const broken = (url: URL) => url.pathname === '/api/v1/movies'
  await page.route(broken, route => route.fulfill({
    status: 503, contentType: 'application/problem+json',
    body: JSON.stringify({ type: 'about:blank', title: 'Meşgul', status: 503, detail: 'Sunucu şu anda yoğun.' }),
  }))
  await page.getByLabel('Sırala').selectOption('Ada göre')
  await expect(page.getByRole('main').getByText('Sunucu şu anda yoğun.')).toBeVisible()
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Filmler')

  await page.unroute(broken)
  await page.getByLabel('Sırala').selectOption('IMDb puanı')
  await page.getByLabel('Sırala').selectOption('Ada göre')
  await expect(tiles(page)).toHaveText([new RegExp(`Alfa ${word}`), new RegExp(`Beta ${word}`)])
  await expect(page.getByText('Sunucu şu anda yoğun.')).toHaveCount(0)
})

test('adresteki bozuk süzgeçler sayfayı bozmaz', async ({ page, catalog }) => {
  await catalog.movie()
  for (const [path, heading] of [
    ['/filmler?tur=ABC', 'Filmler'], ['/filmler?sayfa=99999999999', 'Filmler'], ['/filmler?sayfa=-3', 'Filmler'],
    ['/filmler?sayfa=x&sirala=yok&tur=a&tur=b', 'Filmler'], [`/filmler?ara=${'x'.repeat(300)}`, 'Filmler'],
    ['/oyuncular?sayfa=99999999999', 'Oyuncular'],
  ]) {
    const response = await page.goto(path!)
    expect(response!.status(), path).toBe(200)
    await expect(page.getByRole('heading', { level: 1 }), path).toHaveText(heading!)
  }
})

test('listeler küçük, film sayfası asıl görseli kullanır', async ({ page, catalog }) => {
  const actor = await catalog.actor(undefined, png(BLUE))
  const movie = await catalog.movie({ actorIds: [actor.id] }, png(BLUE, CREAM, 1000, 1500))
  expect(movie.posterThumbUrl).not.toBe(movie.posterUrl)
  await open(page, `/filmler?ara=${encodeURIComponent(movie.title)}`)
  const image = tiles(page).locator('img')
  await expect(image).toHaveAttribute('src', movie.posterThumbUrl)
  await expect.poll(() => image.evaluate((element: HTMLImageElement) => element.naturalWidth)).toBeGreaterThan(0)
  await open(page, `/filmler/${movie.id}`)
  await expect(page.getByRole('img', { name: `${movie.title} afişi` })).toHaveAttribute('src', movie.posterUrl)
  await expect(page.getByRole('region', { name: 'Oyuncular' }).locator('img')).toHaveAttribute('src', actor.photoThumbUrl!)
})

test('uzun liste sayfalara bölünür', async ({ page, catalog }) => {
  const word = unique()
  const genreIds = [(await catalog.genre()).id]
  const languageIds = [(await catalog.language()).id]
  for (let i = 1; i <= 31; i++) {
    await catalog.movie({ title: `Film ${String(i).padStart(2, '0')} ${word}`, genreIds, languageIds })
  }
  await open(page, `/filmler?ara=${word}&sirala=ad`)
  await expect(tiles(page)).toHaveCount(30)
  await page.getByRole('link', { name: 'Sonraki' }).click()
  await expect(page).toHaveURL(/[?&]sayfa=2/)
  await expect(tiles(page)).toHaveText([new RegExp(`Film 31 ${word}`)])
  await expect(page.getByText('2 / 2')).toBeVisible()
  await page.getByLabel('Sırala').selectOption('Son eklenen')
  await expect(page).toHaveURL(`/filmler?ara=${word}`)
  await expect(tiles(page)).toHaveCount(30)
})

test('film sayfası JavaScript olmadan da eksiksizdir', async ({ browser, baseURL, catalog }) => {
  const actor = await catalog.actor()
  const genre = await catalog.genre()
  const movie = await catalog.movie({
    title: `Uzak "Yol" & <Ev> ${unique()}`, description: 'Birinci satır.\nİkinci satır.', releaseDate: '1999-12-31',
    rating: 8.4, actorIds: [actor.id], genreIds: [genre.id],
  }, png(BLUE))
  const similar = await catalog.movie({ genreIds: [genre.id] })
  const context = await browser.newContext({ javaScriptEnabled: false })
  const page = await context.newPage()
  const response = await page.goto(`/filmler/${movie.id}`)

  expect(response!.status()).toBe(200)
  await expect(page).toHaveTitle(`${movie.title} (1999) | CineVerse`)
  const meta = (property: string) => page.locator(`meta[property="${property}"]`)
  await expect(meta('og:title')).toHaveAttribute('content', `${movie.title} (1999)`)
  await expect(meta('og:description')).toHaveAttribute('content', 'Birinci satır. İkinci satır.')
  await expect(meta('og:type')).toHaveAttribute('content', 'video.movie')
  await expect(meta('og:image')).toHaveAttribute('content', `${baseURL}${movie.posterUrl}`)
  await expect(page.locator('meta[name="description"]')).toHaveAttribute('content', /Birinci satır/)
  await expect(page.locator('html')).toHaveAttribute('lang', 'tr')
  await expectBackground(page, movie.theme.bg)

  await expect(page.getByRole('heading', { level: 1 })).toHaveText(movie.title)
  await expect(page.getByRole('region', { name: 'Film bilgileri' })).toContainText('31 Aralık 1999')
  await expect(page.getByRole('region', { name: 'Film bilgileri' })).toContainText('8,4')
  await expect(page.getByRole('region', { name: 'Oyuncular' }).getByRole('link', { name: actor.name })).toHaveAttribute('href', `/oyuncular/${actor.id}`)
  await expect(page.getByRole('region', { name: 'Bunu sevdiysen' }).getByRole('link')).toContainText(similar.title)
  const poster = page.getByRole('img', { name: `${movie.title} afişi` })
  await expect.poll(() => poster.evaluate((image: HTMLImageElement) => image.naturalWidth)).toBeGreaterThan(0)
  await context.close()
})

test('oyuncu sayfası filmlerini gösterir', async ({ page, catalog }) => {
  const actor = await catalog.actor(undefined, png(BLUE))
  const movie = await catalog.movie({ actorIds: [actor.id] })
  await open(page, `/filmler/${movie.id}`)
  await page.getByRole('region', { name: 'Oyuncular' }).getByRole('link', { name: actor.name }).click()
  await expect(page).toHaveURL(`/oyuncular/${actor.id}`)
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(actor.name)
  await expect(page.getByText('Katalogda 1 filmi var')).toBeVisible()
  await expect(page.getByRole('region', { name: 'Filmleri' }).getByRole('link')).toContainText(movie.title)
})

test('oynatıcı ancak istenince yüklenir', async ({ page, catalog }) => {
  const contacted: string[] = []
  await page.route(/youtube/, (route) => {
    contacted.push(route.request().url())
    return route.fulfill({ contentType: 'text/html', body: '<title>oynatıcı</title>' })
  })
  const movie = await catalog.movie({ trailerUrl: 'https://www.youtube.com/watch?v=dQw4w9WgXcQ' })
  await open(page, `/filmler/${movie.id}`)
  const button = page.getByRole('button', { name: 'Fragmanı izle' })
  expect(contacted).toEqual([])
  await button.click()
  const trailer = page.getByRole('dialog', { name: `${movie.title}, fragman` })
  await expect(trailer).toBeVisible()
  await expect.poll(() => contacted).toEqual([expect.stringMatching(/^https:\/\/www\.youtube-nocookie\.com\/embed\/dQw4w9WgXcQ/)])
  await trailer.getByRole('button', { name: 'Kapat' }).click()
  await expect(trailer).toBeHidden()
  await expect(button).toBeFocused()
})

test.describe('yorumlar', () => {
  const section = (page: Page) => page.getByRole('region', { name: 'Sen ne düşündün?' })
  const comments = (page: Page) => section(page).getByRole('article')

  test('üye yorum yazar ve kendi yorumunu siler', async ({ page, catalog, accounts, admin }) => {
    const movie = await catalog.movie()
    const member = await accounts.asMember(page)
    await admin.api.comment(movie.id, 'Yöneticinin yorumu')
    await open(page, `/filmler/${movie.id}`)
    await expect(comments(page)).toHaveCount(1)
    const share = section(page).getByRole('button', { name: 'Yorumu paylaş' })
    await expect(share).toBeDisabled()
    await section(page).getByLabel('Yorumun').fill('  Çok beğendim  ')
    await share.click()

    await expect(section(page).getByRole('status')).toHaveText('Yorumun paylaşıldı.')
    await expect(comments(page)).toHaveCount(2)
    await expect(comments(page).first()).toContainText('Çok beğendim')
    await expect(comments(page).first()).toContainText(member.username)
    await expect(section(page).getByLabel('Yorumun')).toHaveValue('')
    await expect(comments(page).last().getByRole('button')).toHaveCount(0)

    await page.reload()
    await ready(page)
    await comments(page).first().getByRole('button', { name: /^Sil/ }).click()
    const confirm = page.getByRole('alertdialog', { name: 'Yorum silinsin mi?' })
    await confirm.getByRole('button', { name: 'Vazgeç' }).click()
    await expect(comments(page)).toHaveCount(2)
    await comments(page).first().getByRole('button', { name: /^Sil/ }).click()
    await confirm.getByRole('button', { name: 'Yorumu sil' }).click()
    await expect(comments(page)).toHaveText([/Yöneticinin yorumu/])
    await page.reload()
    await expect(comments(page)).toHaveText([/Yöneticinin yorumu/])
  })

  test('yönetici başkasının yorumunu siler', async ({ page, browser, catalog, accounts }) => {
    const movie = await catalog.movie()
    const other = await browser.newContext()
    const otherPage = await other.newPage()
    await accounts.asMember(otherPage)
    await open(otherPage, `/filmler/${movie.id}`)
    await section(otherPage).getByLabel('Yorumun').fill('Uygunsuz')
    await section(otherPage).getByRole('button', { name: 'Yorumu paylaş' }).click()
    await expect(comments(otherPage)).toHaveCount(1)
    await other.close()

    await accounts.asAdmin(page)
    await open(page, `/filmler/${movie.id}`)
    await comments(page).getByRole('button', { name: /^Sil/ }).click()
    await page.getByRole('alertdialog').getByRole('button', { name: 'Yorumu sil' }).click()
    await expect(section(page).getByText('Henüz yorum yok.', { exact: false })).toBeVisible()
  })

  test('ziyaretçi girişten sonra filme döner', async ({ page, catalog, accounts }) => {
    const movie = await catalog.movie()
    const member = await accounts.register()
    await open(page, `/filmler/${movie.id}`)
    await expect(section(page).getByLabel('Yorumun')).toHaveCount(0)
    await section(page).getByRole('link', { name: 'Giriş yap' }).click()
    await page.getByLabel('Kullanıcı adı').fill(member.username)
    await page.getByLabel('Parola').fill(PASSWORD)
    await page.getByRole('button', { name: 'Giriş yap' }).click()
    await expect(page).toHaveURL(`/filmler/${movie.id}`)
    await expect(section(page).getByLabel('Yorumun')).toBeVisible()
  })

  test('oturum düşerse yazılan yorum girişten sonra durur', async ({ page, context, catalog, accounts, problems }) => {
    problems.expectConsole(/status of 401/)
    const movie = await catalog.movie()
    const member = await accounts.asMember(page)
    await open(page, `/filmler/${movie.id}`)
    await section(page).getByLabel('Yorumun').fill('Uzun uzun yazdığım yorum')
    await context.clearCookies()
    await section(page).getByRole('button', { name: 'Yorumu paylaş' }).click()
    await section(page).getByRole('link', { name: 'Giriş yap' }).click()
    await page.getByLabel('Kullanıcı adı').fill(member.username)
    await page.getByLabel('Parola').fill(PASSWORD)
    await page.getByRole('button', { name: 'Giriş yap' }).click()
    await expect(page).toHaveURL(`/filmler/${movie.id}`)
    await expect(section(page).getByLabel('Yorumun')).toHaveValue('Uzun uzun yazdığım yorum')
    await section(page).getByRole('button', { name: 'Yorumu paylaş' }).click()
    await expect(comments(page)).toHaveText([/Uzun uzun yazdığım yorum/])
    await page.reload()
    await ready(page)
    await expect(section(page).getByLabel('Yorumun')).toHaveValue('')
  })

  test('eski yorumlar istenince yüklenir', async ({ page, catalog, admin }) => {
    const movie = await catalog.movie()
    for (let i = 1; i <= 21; i++) {
      await admin.api.comment(movie.id, `Yorum no ${i}.`)
    }
    await open(page, `/filmler/${movie.id}`)
    await expect(comments(page)).toHaveCount(20)
    await section(page).getByRole('button', { name: 'Daha fazla yorum' }).click()
    await expect(comments(page)).toHaveCount(21)
    await expect(comments(page).last()).toContainText('Yorum no 1.')
    await expect(section(page).getByRole('button', { name: 'Daha fazla yorum' })).toHaveCount(0)
  })
})
