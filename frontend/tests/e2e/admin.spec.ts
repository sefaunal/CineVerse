import type { Page } from '@playwright/test'
import { BLUE, expect, file, GREEN, open, png, ready, RED, test, unique } from './support/fixtures'

const editor = (page: Page) => page.getByRole('region', { name: /^(Add|Edit) (movie|actor)$/ })
const loaded = (page: Page, name: string) =>
  page.getByRole('img', { name }).evaluate((image: HTMLImageElement) => image.naturalWidth)

test.beforeEach(({ page, accounts }) => accounts.asAdmin(page))

test('a movie is added, edited and deleted', async ({ page, catalog }) => {
  const genre = await catalog.genre()
  const language = await catalog.language()
  const actor = await catalog.actor()
  const title = `Long Road ${unique()}`

  await open(page, '/admin')
  await expect(page).toHaveURL('/admin/movies')
  await page.getByRole('button', { name: 'Add movie' }).click()
  await expect(editor(page)).toBeFocused()
  await editor(page).getByLabel('Choose poster').setInputFiles(file(png(RED)))
  await expect.poll(() => loaded(page, 'Preview of the chosen image')).toBeGreaterThan(0)
  await editor(page).getByLabel('Title').fill(title)
  await editor(page).getByLabel('Description').fill('A journey.')
  await editor(page).getByLabel('Release date').fill('2021-03-04')
  await editor(page).getByLabel('IMDb rating').fill('8.4')
  await editor(page).getByLabel('Trailer address').fill('https://vimeo.com/76979871')
  await editor(page).getByRole('checkbox', { name: genre.name }).press('Space')
  await editor(page).getByRole('checkbox', { name: language.name }).press('Space')
  await editor(page).getByLabel('Actors').fill(actor.name)
  await editor(page).getByRole('button', { name: `Add ${actor.name}` }).click()
  await editor(page).getByRole('button', { name: 'Save' }).click()
  await expect(editor(page).getByRole('status').filter({ hasText: `Added ${title}.` })).toBeVisible()
  await catalog.adopt('movies', title)
  await expect(page.getByRole('row', { name: title })).toContainText('8.4')

  await editor(page).getByRole('link', { name: 'Open movie page' }).click()
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(title)
  await expect(page.getByRole('region', { name: 'Cast' }).getByRole('link', { name: actor.name })).toBeVisible()
  const address = page.url()
  const poster = await page.getByRole('img', { name: `Poster of ${title}` }).getAttribute('src')

  // Only the title changes; the poster stays.
  await open(page, '/admin/movies')
  await page.getByRole('searchbox', { name: 'Search movies' }).fill(title)
  await expect(page.getByRole('row')).toHaveCount(2)
  await page.getByRole('button', { name: title }).click()
  await expect(editor(page).getByLabel('IMDb rating')).toHaveValue('8.4')
  await expect(editor(page).getByRole('checkbox', { name: genre.name })).toBeChecked()
  await editor(page).getByLabel('Title').fill(`${title} 2`)
  await editor(page).getByRole('button', { name: 'Save' }).click()
  await expect(editor(page).getByRole('status').filter({ hasText: `Saved ${title} 2.` })).toBeVisible()
  await open(page, address)
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(`${title} 2`)
  await expect(page.getByRole('img', { name: `Poster of ${title} 2` })).toHaveAttribute('src', poster!)

  // A new poster replaces the old one.
  await open(page, '/admin/movies')
  await page.getByRole('searchbox', { name: 'Search movies' }).fill(title)
  await expect(page.getByRole('row')).toHaveCount(2)
  await page.getByRole('button', { name: `${title} 2` }).click()
  await editor(page).getByLabel('Change poster').setInputFiles(file(png(BLUE)))
  await editor(page).getByRole('button', { name: 'Save' }).click()
  await expect(page.getByRole('img', { name: 'Saved image' })).not.toHaveAttribute('src', poster!)
  expect((await page.request.get(poster!)).status()).toBe(404)

  await editor(page).getByRole('button', { name: 'Delete movie' }).click()
  await page.getByRole('alertdialog', { name: 'Delete this movie?' }).getByRole('button', { name: 'Delete movie' }).click()
  await expect(page.getByRole('status').filter({ hasText: `Deleted ${title} 2.` })).toBeVisible()
  await expect(page.getByRole('row')).toHaveCount(0)
  expect((await page.request.get(address)).status()).toBe(404)
})

test('an incomplete movie is not saved, errors appear at the fields', async ({ page, problems }) => {
  problems.expectConsole(/status of 400/)
  await open(page, '/admin/movies')
  await page.getByRole('button', { name: 'Add movie' }).click()
  await editor(page).getByLabel('IMDb rating').fill('good')
  await editor(page).getByRole('button', { name: 'Save' }).click()
  for (const label of ['Title', 'Description', 'Release date', 'IMDb rating']) {
    await expect(editor(page).getByLabel(label)).toHaveAttribute('aria-invalid', 'true')
  }
})

test('an actor is added, keeps the photo, and cannot be deleted while in a movie', async ({ page, catalog, problems }) => {
  problems.expectConsole(/status of 409/)
  const name = `Jane ${unique()}`
  await open(page, '/admin/actors')
  await page.getByRole('button', { name: 'Add actor' }).click()
  await editor(page).getByLabel('Choose photo').setInputFiles(file(png(GREEN)))
  await editor(page).getByLabel('Full name').fill(name)
  await editor(page).getByRole('radio', { name: 'Female' }).press('Space')
  await editor(page).getByRole('button', { name: 'Save' }).click()
  await expect(editor(page).getByRole('status')).toHaveText(`Added ${name}.`)
  await catalog.adopt('actors', name)
  const photo = await page.getByRole('img', { name: 'Saved image' }).getAttribute('src')

  await editor(page).getByText('Other', { exact: true }).click()
  await editor(page).getByRole('button', { name: 'Save' }).click()
  await expect(editor(page).getByRole('status')).toHaveText(`Saved ${name}.`)
  await expect(page.getByRole('img', { name: 'Saved image' })).toHaveAttribute('src', photo!)

  const { items } = await catalog.api.get<{ items: { id: string }[] }>(`/actors?q=${encodeURIComponent(name)}`)
  const movie = await catalog.movie({ actorIds: [items[0]!.id] })
  const dialog = page.getByRole('alertdialog', { name: 'Delete this actor?' })
  await editor(page).getByRole('button', { name: 'Delete actor' }).click()
  await dialog.getByRole('button', { name: 'Delete actor' }).click()
  await expect(dialog.getByRole('alert')).toContainText(/movie/i)

  await catalog.api.send('DELETE', `/admin/movies/${movie.id}`)
  await dialog.getByRole('button', { name: 'Delete actor' }).click()
  await expect(dialog).toBeHidden()
  await expect(page.getByRole('status').filter({ hasText: `Deleted ${name}.` })).toBeVisible()
  expect((await page.request.get(photo!)).status()).toBe(404)
})

for (const [path, kind] of [['/admin/genres', 'genres'], ['/admin/languages', 'languages']] as const) {
  test(`${path}: adding, renaming, refusing to delete one in use`, async ({ page, catalog, problems }) => {
    problems.expectConsole(/status of 409/)
    const name = `Sample ${unique()}`
    await open(page, path)
    await page.getByLabel(/^New (genre|language)$/).fill(name)
    await page.getByRole('button', { name: 'Add' }).click()
    await expect(page.getByRole('main').getByRole('status')).toHaveText(`Added ${name}.`)

    await page.getByRole('button', { name: `Edit: ${name}` }).click()
    const field = page.getByLabel(`New name for ${name}`)
    await expect(field).toBeFocused()
    await field.fill(`${name} B`)
    await field.press('Enter')
    await expect(page.getByRole('main').getByRole('status')).toHaveText(`Saved ${name} B.`)
    await catalog.adopt(kind, `${name} B`)

    await page.getByLabel(/^New (genre|language)$/).fill(`${name} b`.toUpperCase())
    await page.getByRole('button', { name: 'Add' }).click()
    await expect(page.getByLabel(/^New (genre|language)$/)).toHaveAccessibleDescription(/already/i)

    const term = (await catalog.api.get<{ id: string, name: string }[]>(`/${kind}`)).find(item => item.name === `${name} B`)!
    const movie = await catalog.movie(kind === 'genres' ? { genreIds: [term.id] } : { languageIds: [term.id] })
    const dialog = page.getByRole('alertdialog', { name: `Delete ${name} B?` })
    await page.getByRole('button', { name: `Delete: ${name} B` }).click()
    await dialog.getByRole('button', { name: 'Delete' }).click()
    await expect(dialog.getByRole('alert')).toContainText(/movie/i)

    await catalog.api.send('DELETE', `/admin/movies/${movie.id}`)
    await dialog.getByRole('button', { name: 'Delete' }).click()
    await expect(page.getByRole('main').getByRole('status')).toHaveText(`Deleted ${name} B.`)
    await expect(page.getByText(`${name} B`, { exact: true })).toHaveCount(0)
  })
}

test('banning a member ends the open session', async ({ page, browser, catalog, accounts, problems }) => {
  problems.expectConsole(/status of 401/)
  const movie = await catalog.movie()
  const context = await browser.newContext()
  const memberPage = await context.newPage()
  const member = await accounts.asMember(memberPage)
  await open(memberPage, `/movies/${movie.id}`)

  await open(page, '/admin/members')
  await page.getByRole('searchbox', { name: 'Search members' }).fill(member.username)
  const row = page.getByRole('listitem').filter({ hasText: member.email })
  await row.getByRole('button', { name: `Ban: ${member.username}` }).click()
  await page.getByRole('alertdialog', { name: 'Ban this member?' }).getByRole('button', { name: 'Ban' }).click()
  await expect(row).toContainText('member, banned', { ignoreCase: true })

  await memberPage.getByLabel('Your comment').fill('Still here')
  await memberPage.getByRole('button', { name: 'Post comment' }).click()
  await expect(memberPage.getByRole('region', { name: 'What did you think?' }).getByRole('link', { name: 'Log in' })).toBeVisible()
  await expect(memberPage.getByText('Still here')).toHaveCount(0)
  await context.close()

  await row.getByRole('button', { name: `Open account: ${member.username}` }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: 'Open account' }).click()
  await expect(row).toContainText('member, active', { ignoreCase: true })
})

test('administrators cannot ban themselves', async ({ page }) => {
  await open(page, '/admin/members')
  await page.getByRole('searchbox', { name: 'Search members' }).fill(process.env.E2E_ADMIN_USERNAME!)
  const row = page.getByRole('listitem').filter({ hasText: 'This is you' })
  await expect(row).toBeVisible()
  await expect(row.getByRole('button')).toHaveCount(0)
})

test('the panel opens after a reload as well', async ({ page }) => {
  for (const [path, heading] of [['movies', 'Movies'], ['actors', 'Actors'], ['genres', 'Genres'], ['languages', 'Languages'], ['members', 'Members']]) {
    await open(page, `/admin/${path}`)
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(heading!)
    await page.reload()
    await ready(page)
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(heading!)
  }
})
