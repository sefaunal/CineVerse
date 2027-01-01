import type { Page } from '@playwright/test'
import { BLUE, CREAM, expect, expectPalette, open, PASSWORD, png, ready, test, unique } from './support/fixtures'

const tiles = (page: Page) => page.getByRole('main').getByRole('listitem').getByRole('link')
const summary = (page: Page) => page.getByRole('main').getByRole('status')

test('filters live in the address', async ({ page, catalog }) => {
  const word = unique()
  const drama = await catalog.genre()
  const comedy = await catalog.genre()
  const shared = { languageIds: [(await catalog.language()).id] }
  await catalog.movie({ ...shared, title: `Beta ${word}`, genreIds: [drama.id], rating: 9, releaseDate: '2001-01-01' })
  await catalog.movie({ ...shared, title: `Alpha ${word}`, genreIds: [drama.id], rating: 5, releaseDate: '2010-01-01' })
  await catalog.movie({ ...shared, title: `Gamma ${word}`, genreIds: [comedy.id], rating: 7, releaseDate: '1990-01-01' })
  const expectTitles = (...titles: string[]) => expect(tiles(page)).toHaveText(titles.map(title => new RegExp(`^\\s*${title} ${word}`)))

  await open(page, `/movies?q=${word}`)
  await expectTitles('Gamma', 'Alpha', 'Beta')
  const sort = page.getByLabel('Sort')
  await sort.selectOption('Title')
  await expectTitles('Alpha', 'Beta', 'Gamma')
  await expect(page).toHaveURL(`/movies?q=${word}&sort=title`)
  await sort.selectOption('IMDb rating')
  await expectTitles('Beta', 'Gamma', 'Alpha')
  await sort.selectOption('Release date')
  await expectTitles('Alpha', 'Beta', 'Gamma')

  await page.getByRole('navigation', { name: 'Filter by genre' }).getByRole('link', { name: drama.name }).click()
  await expectTitles('Alpha', 'Beta')
  await expect(summary(page)).toContainText('2 movies')
  expect(Object.fromEntries(new URL(page.url()).searchParams)).toEqual({ q: word, genre: drama.id, sort: 'release' })

  await page.reload()
  await ready(page)
  await expectTitles('Alpha', 'Beta')
  await expect(sort).toHaveValue('release')
  await page.goBack()
  await expectTitles('Alpha', 'Beta', 'Gamma')
  await page.getByRole('link', { name: 'Clear search' }).click()
  await expect(page).toHaveURL('/movies?sort=release')
})

test('the page survives a failed refresh and recovers', async ({ page, catalog, problems }) => {
  problems.expectConsole(/status of 503/)
  const word = unique()
  await catalog.movie({ title: `Alpha ${word}` })
  await catalog.movie({ title: `Beta ${word}` })
  await open(page, `/movies?q=${word}`)
  const broken = (url: URL) => url.pathname === '/api/v1/movies'
  await page.route(broken, route => route.fulfill({
    status: 503, contentType: 'application/problem+json',
    body: JSON.stringify({ type: 'about:blank', title: 'Busy', status: 503, detail: 'The server is busy.' }),
  }))
  await page.getByLabel('Sort').selectOption('Title')
  await expect(page.getByRole('main').getByText('The server is busy.')).toBeVisible()
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Movies')

  await page.unroute(broken)
  await page.getByLabel('Sort').selectOption('IMDb rating')
  await page.getByLabel('Sort').selectOption('Title')
  await expect(tiles(page)).toHaveText([new RegExp(`Alpha ${word}`), new RegExp(`Beta ${word}`)])
  await expect(page.getByText('The server is busy.')).toHaveCount(0)
})

test('broken filters in the address do not break the page', async ({ page, catalog }) => {
  await catalog.movie()
  for (const [path, heading] of [
    ['/movies?genre=ABC', 'Movies'], ['/movies?page=99999999999', 'Movies'], ['/movies?page=-3', 'Movies'],
    ['/movies?page=x&sort=none&genre=a&genre=b', 'Movies'], [`/movies?q=${'x'.repeat(300)}`, 'Movies'],
    ['/actors?page=99999999999', 'Actors'],
  ]) {
    const response = await page.goto(path!)
    expect(response!.status(), path).toBe(200)
    await expect(page.getByRole('heading', { level: 1 }), path).toHaveText(heading!)
  }
})

test('lists use the small image, the movie page the original', async ({ page, catalog }) => {
  const actor = await catalog.actor(undefined, png(BLUE))
  const movie = await catalog.movie({ actorIds: [actor.id] }, png(BLUE, CREAM, 1000, 1500))
  expect(movie.posterThumbUrl).not.toBe(movie.posterUrl)
  await open(page, `/movies?q=${encodeURIComponent(movie.title)}`)
  const image = tiles(page).locator('img')
  await expect(image).toHaveAttribute('src', movie.posterThumbUrl)
  await expect.poll(() => image.evaluate((element: HTMLImageElement) => element.naturalWidth)).toBeGreaterThan(0)
  await open(page, `/movies/${movie.id}`)
  await expect(page.getByRole('img', { name: `Poster of ${movie.title}` })).toHaveAttribute('src', movie.posterUrl)
  await expect(page.getByRole('region', { name: 'Cast' }).locator('img')).toHaveAttribute('src', actor.photoThumbUrl!)
})

test('long lists are split into pages', async ({ page, catalog }) => {
  const word = unique()
  const genreIds = [(await catalog.genre()).id]
  const languageIds = [(await catalog.language()).id]
  for (let i = 1; i <= 31; i++) {
    await catalog.movie({ title: `Film ${String(i).padStart(2, '0')} ${word}`, genreIds, languageIds })
  }
  await open(page, `/movies?q=${word}&sort=title`)
  await expect(tiles(page)).toHaveCount(30)
  await page.getByRole('link', { name: 'Next' }).click()
  await expect(page).toHaveURL(/[?&]page=2/)
  await expect(tiles(page)).toHaveText([new RegExp(`Film 31 ${word}`)])
  await expect(page.getByText('2 / 2')).toBeVisible()
  await page.getByLabel('Sort').selectOption('Recently added')
  await expect(page).toHaveURL(`/movies?q=${word}`)
  await expect(tiles(page)).toHaveCount(30)
})

test('the movie page is complete without JavaScript', async ({ browser, baseURL, catalog }) => {
  const actor = await catalog.actor()
  const genre = await catalog.genre()
  const movie = await catalog.movie({
    title: `Long "Road" & <House> ${unique()}`, description: 'First line.\nSecond line.', releaseDate: '1999-12-31',
    rating: 8.4, actorIds: [actor.id], genreIds: [genre.id],
  }, png(BLUE))
  const similar = await catalog.movie({ genreIds: [genre.id] })
  const context = await browser.newContext({ javaScriptEnabled: false })
  const page = await context.newPage()
  const response = await page.goto(`/movies/${movie.id}`)

  expect(response!.status()).toBe(200)
  await expect(page).toHaveTitle(`${movie.title} (1999) | CineVerse`)
  const meta = (property: string) => page.locator(`meta[property="${property}"]`)
  await expect(meta('og:title')).toHaveAttribute('content', `${movie.title} (1999)`)
  await expect(meta('og:description')).toHaveAttribute('content', 'First line. Second line.')
  await expect(meta('og:type')).toHaveAttribute('content', 'video.movie')
  await expect(meta('og:image')).toHaveAttribute('content', `${baseURL}${movie.posterUrl}`)
  await expect(page.locator('meta[name="description"]')).toHaveAttribute('content', /First line/)
  await expect(page.locator('html')).toHaveAttribute('lang', 'en')
  await expectPalette(page, movie.theme)

  await expect(page.getByRole('heading', { level: 1 })).toHaveText(movie.title)
  await expect(page.getByRole('region', { name: 'Movie details' })).toContainText('December 31, 1999')
  await expect(page.getByRole('region', { name: 'Movie details' })).toContainText('8.4')
  await expect(page.getByRole('region', { name: 'Cast' }).getByRole('link', { name: actor.name })).toHaveAttribute('href', `/actors/${actor.id}`)
  await expect(page.getByRole('region', { name: 'If you liked this' }).getByRole('link')).toContainText(similar.title)
  const poster = page.getByRole('img', { name: `Poster of ${movie.title}` })
  await expect.poll(() => poster.evaluate((image: HTMLImageElement) => image.naturalWidth)).toBeGreaterThan(0)
  await context.close()
})

test('the actor page shows their movies', async ({ page, catalog }) => {
  const actor = await catalog.actor(undefined, png(BLUE))
  const movie = await catalog.movie({ actorIds: [actor.id] })
  await open(page, `/movies/${movie.id}`)
  await page.getByRole('region', { name: 'Cast' }).getByRole('link', { name: actor.name }).click()
  await expect(page).toHaveURL(`/actors/${actor.id}`)
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(actor.name)
  await expect(page.getByText('1 movie in the catalogue')).toBeVisible()
  await expect(page.getByRole('region', { name: 'Movies' }).getByRole('link')).toContainText(movie.title)
})

test('the player loads only on request', async ({ page, catalog }) => {
  const contacted: string[] = []
  await page.route(/youtube/, (route) => {
    contacted.push(route.request().url())
    return route.fulfill({ contentType: 'text/html', body: '<title>player</title>' })
  })
  const movie = await catalog.movie({ trailerUrl: 'https://www.youtube.com/watch?v=dQw4w9WgXcQ' })
  await open(page, `/movies/${movie.id}`)
  const button = page.getByRole('button', { name: 'Watch trailer' })
  expect(contacted).toEqual([])
  await button.click()
  const trailer = page.getByRole('dialog', { name: `${movie.title}, trailer` })
  await expect(trailer).toBeVisible()
  await expect.poll(() => contacted).toEqual([expect.stringMatching(/^https:\/\/www\.youtube-nocookie\.com\/embed\/dQw4w9WgXcQ/)])
  await trailer.getByRole('button', { name: 'Close' }).click()
  await expect(trailer).toBeHidden()
  await expect(button).toBeFocused()
})

test.describe('comments', () => {
  const section = (page: Page) => page.getByRole('region', { name: 'What did you think?' })
  const comments = (page: Page) => section(page).getByRole('article')

  test('a member writes a comment and deletes it', async ({ page, catalog, accounts, admin }) => {
    const movie = await catalog.movie()
    const member = await accounts.asMember(page)
    await admin.api.comment(movie.id, 'Comment of the administrator')
    await open(page, `/movies/${movie.id}`)
    await expect(comments(page)).toHaveCount(1)
    const share = section(page).getByRole('button', { name: 'Post comment' })
    await expect(share).toBeDisabled()
    await section(page).getByLabel('Your comment').fill('  I liked it a lot  ')
    await share.click()

    await expect(section(page).getByRole('status')).toHaveText('Your comment is posted.')
    await expect(comments(page)).toHaveCount(2)
    await expect(comments(page).first()).toContainText('I liked it a lot')
    await expect(comments(page).first()).toContainText(member.username)
    await expect(section(page).getByLabel('Your comment')).toHaveValue('')
    await expect(comments(page).last().getByRole('button')).toHaveCount(0)

    await page.reload()
    await ready(page)
    await comments(page).first().getByRole('button', { name: /^Delete/ }).click()
    const confirm = page.getByRole('alertdialog', { name: 'Delete this comment?' })
    await confirm.getByRole('button', { name: 'Cancel' }).click()
    await expect(comments(page)).toHaveCount(2)
    await comments(page).first().getByRole('button', { name: /^Delete/ }).click()
    await confirm.getByRole('button', { name: 'Delete comment' }).click()
    await expect(comments(page)).toHaveText([/Comment of the administrator/])
    await page.reload()
    await expect(comments(page)).toHaveText([/Comment of the administrator/])
  })

  test('the administrator deletes the comment of someone else', async ({ page, browser, catalog, accounts }) => {
    const movie = await catalog.movie()
    const other = await browser.newContext()
    const otherPage = await other.newPage()
    await accounts.asMember(otherPage)
    await open(otherPage, `/movies/${movie.id}`)
    await section(otherPage).getByLabel('Your comment').fill('Offensive')
    await section(otherPage).getByRole('button', { name: 'Post comment' }).click()
    await expect(comments(otherPage)).toHaveCount(1)
    await other.close()

    await accounts.asAdmin(page)
    await open(page, `/movies/${movie.id}`)
    await comments(page).getByRole('button', { name: /^Delete/ }).click()
    await page.getByRole('alertdialog').getByRole('button', { name: 'Delete comment' }).click()
    await expect(section(page).getByText('No comments yet.', { exact: false })).toBeVisible()
  })

  test('a visitor returns to the movie after logging in', async ({ page, catalog, accounts }) => {
    const movie = await catalog.movie()
    const member = await accounts.register()
    await open(page, `/movies/${movie.id}`)
    await expect(section(page).getByLabel('Your comment')).toHaveCount(0)
    await section(page).getByRole('link', { name: 'Log in' }).click()
    await page.getByLabel('User name').fill(member.username)
    await page.getByLabel('Password').fill(PASSWORD)
    await page.getByRole('button', { name: 'Log in' }).click()
    await expect(page).toHaveURL(`/movies/${movie.id}`)
    await expect(section(page).getByLabel('Your comment')).toBeVisible()
  })

  test('a comment written in an expired session survives the login', async ({ page, context, catalog, accounts, problems }) => {
    problems.expectConsole(/status of 401/)
    const movie = await catalog.movie()
    const member = await accounts.asMember(page)
    await open(page, `/movies/${movie.id}`)
    await section(page).getByLabel('Your comment').fill('A comment that took a while to write')
    await context.clearCookies()
    await section(page).getByRole('button', { name: 'Post comment' }).click()
    await section(page).getByRole('link', { name: 'Log in' }).click()
    await page.getByLabel('User name').fill(member.username)
    await page.getByLabel('Password').fill(PASSWORD)
    await page.getByRole('button', { name: 'Log in' }).click()
    await expect(page).toHaveURL(`/movies/${movie.id}`)
    await expect(section(page).getByLabel('Your comment')).toHaveValue('A comment that took a while to write')
    await section(page).getByRole('button', { name: 'Post comment' }).click()
    await expect(comments(page)).toHaveText([/A comment that took a while to write/])
    await page.reload()
    await ready(page)
    await expect(section(page).getByLabel('Your comment')).toHaveValue('')
  })

  test('older comments load on request', async ({ page, catalog, admin }) => {
    const movie = await catalog.movie()
    for (let i = 1; i <= 21; i++) {
      await admin.api.comment(movie.id, `Comment no ${i}.`)
    }
    await open(page, `/movies/${movie.id}`)
    await expect(comments(page)).toHaveCount(20)
    await section(page).getByRole('button', { name: 'More comments' }).click()
    await expect(comments(page)).toHaveCount(21)
    await expect(comments(page).last()).toContainText('Comment no 1.')
    await expect(section(page).getByRole('button', { name: 'More comments' })).toHaveCount(0)
  })
})
