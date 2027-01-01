import { expect, open, ready, test, unique } from './support/fixtures'

const PANEL = ['/admin', '/admin/movies', '/admin/actors', '/admin/genres', '/admin/languages', '/admin/members']

test('visitors of protected pages are sent to the login page', async ({ page }) => {
  for (const path of ['/account', ...PANEL]) {
    const response = await page.request.get(path, { maxRedirects: 0 })
    expect(response.status(), path).toBe(302)
    expect(response.headers().location, path).toBe(`/login?next=${path}`)
  }
})

test('members cannot open the panel', async ({ page, accounts, problems }) => {
  problems.expectConsole(/status of 403/)
  await accounts.asMember(page)
  for (const path of PANEL) {
    const response = await page.goto(path)
    expect(response!.status(), path).toBe(403)
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('This area is closed to you')
  }
  await open(page, '/account')
  await expect(page.getByRole('link', { name: 'Admin panel' })).toHaveCount(0)
})

test('logged in users do not see the login and registration pages', async ({ page, accounts }) => {
  await accounts.asMember(page)
  for (const path of ['/login', '/register']) {
    await page.goto(path)
    await expect(page).toHaveURL('/')
  }
})

test('missing pages return 404', async ({ page, problems }) => {
  problems.expectConsole(/status of 404/)
  for (const path of ['/no-such-page', '/movies/65a000000000000000000001', '/movies/broken', '/actors/65a000000000000000000001']) {
    const response = await page.goto(path)
    expect(response!.status(), path).toBe(404)
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('This page does not exist')
  }
  await ready(page)
  await page.getByRole('button', { name: 'Back to the home page' }).click()
  await expect(page).toHaveURL('/')
  await expect(page.getByRole('heading', { level: 1 })).not.toHaveText('This page does not exist')
})

test('user content never runs as a script', async ({ page, catalog, accounts, admin }) => {
  const word = unique()
  const attack = `<img src=x onerror="window.hacked=1">${word}`
  const breakout = `</script><script>window.hacked=1</script>"'><svg onload=window.hacked=1>${word}`
  const actor = await catalog.actor(attack)
  const movie = await catalog.movie({ title: attack, description: breakout, actorIds: [actor.id] })
  await admin.api.comment(movie.id, breakout)
  await accounts.asMember(page)

  await open(page, `/movies/${movie.id}`)
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(attack)
  await expect(page.getByRole('region', { name: 'Movie details' })).toContainText(breakout)
  await expect(page.getByRole('article')).toContainText(breakout)
  await page.getByLabel('Your comment').fill(attack)
  await page.getByRole('button', { name: 'Post comment' }).click()
  await expect(page.getByRole('article').first()).toContainText(attack)

  for (const path of ['/', `/movies?q=${encodeURIComponent(attack)}`, `/actors/${actor.id}`]) {
    await open(page, path)
    await expect(page.getByText(word).filter({ visible: true }).first()).toBeVisible()
  }
  await page.keyboard.press('/')
  await page.getByRole('searchbox', { name: 'Movie, actor or genre' }).fill(attack)
  await expect(page.getByRole('dialog').getByRole('region', { name: 'Movies' })).toContainText(attack)
  expect(await page.evaluate(() => 'hacked' in window)).toBe(false)
  await expect(page.locator('img[src="x"], svg[onload]')).toHaveCount(0)
})

test('a script tag in a title never receives the nonce of the page', async ({ page, catalog }) => {
  const payload = '<script >x</script><script>window.PWNED=document.domain</script>'
  const word = unique()
  const genreIds = [(await catalog.genre()).id]
  const scripts = async (path: string) => {
    const html = await (await page.request.get(path)).text()
    return { all: html.match(/<script\b/gi)?.length, trusted: html.match(/<script\b[^>]*\bnonce=/gi)?.length }
  }
  // Harmless records of the same structure, for comparison.
  const cleanActor = await catalog.actor()
  const clean = await catalog.movie({ actorIds: [cleanActor.id] })
  const expected = [await scripts('/'), await scripts(`/movies?q=${encodeURIComponent(clean.title)}`), await scripts(`/movies/${clean.id}`), await scripts(`/actors/${cleanActor.id}`)]
  expect(expected[2]!.trusted).toBeGreaterThan(0)

  const actor = await catalog.actor(`${payload}${word}`)
  const movie = await catalog.movie({ title: `${payload}${word}`, description: payload, genreIds, actorIds: [actor.id] })
  const paths = ['/', `/movies?q=${word}`, `/movies/${movie.id}`, `/actors/${actor.id}`]
  for (const [index, path] of paths.entries()) {
    await open(page, path)
    await expect(page.getByText(`${payload}${word}`).filter({ visible: true }).first(), path).toBeVisible()
    expect(await page.evaluate(() => (window as { PWNED?: string }).PWNED), path).toBeUndefined()
    expect(await scripts(path), path).toEqual(expected[index])
  }
})

test('pages allow inline scripts only with a nonce', async ({ page }) => {
  const first = await page.request.get('/movies')
  const second = await page.request.get('/movies')
  const nonce = (response: typeof first) => /script-src [^;]*'nonce-([^']+)'/.exec(response.headers()['content-security-policy'] ?? '')?.[1]
  expect(nonce(first)).toBeTruthy()
  expect(nonce(first)).not.toBe(nonce(second))
  expect(first.headers()['content-security-policy']).not.toMatch(/script-src[^;]*unsafe/)
  expect(first.headers()['x-content-type-options']).toBe('nosniff')
})

test('internal endpoints of the backend are not reachable', async ({ page }) => {
  for (const path of ['/actuator/health', '/actuator', '/api/%2e%2e/actuator/health', '/media/%2e%2e/actuator/health']) {
    expect((await page.request.get(path)).status(), path).toBe(404)
  }
})
