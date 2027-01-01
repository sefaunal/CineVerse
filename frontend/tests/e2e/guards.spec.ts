import { expect, open, ready, test, unique } from './support/fixtures'

const PANEL = ['/yonetim', '/yonetim/filmler', '/yonetim/oyuncular', '/yonetim/turler', '/yonetim/diller', '/yonetim/uyeler']

test('ziyaretçi korunan sayfalardan girişe yönlendirilir', async ({ page }) => {
  for (const path of ['/hesap', ...PANEL]) {
    const response = await page.request.get(path, { maxRedirects: 0 })
    expect(response.status(), path).toBe(302)
    expect(response.headers().location, path).toBe(`/giris?donus=${path}`)
  }
})

test('üye panele giremez', async ({ page, accounts, problems }) => {
  problems.expectConsole(/status of 403/)
  await accounts.asMember(page)
  for (const path of PANEL) {
    const response = await page.goto(path)
    expect(response!.status(), path).toBe(403)
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Burası sana kapalı')
  }
  await open(page, '/hesap')
  await expect(page.getByRole('link', { name: 'Yönetim paneli' })).toHaveCount(0)
})

test('giriş yapmış kullanıcı giriş ve kayıt sayfalarını görmez', async ({ page, accounts }) => {
  await accounts.asMember(page)
  for (const path of ['/giris', '/kayit']) {
    await page.goto(path)
    await expect(page).toHaveURL('/')
  }
})

test('olmayan sayfalar 404 döner', async ({ page, problems }) => {
  problems.expectConsole(/status of 404/)
  for (const path of ['/boyle-bir-sayfa-yok', '/filmler/65a000000000000000000001', '/filmler/bozuk', '/oyuncular/65a000000000000000000001']) {
    const response = await page.goto(path)
    expect(response!.status(), path).toBe(404)
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Bu sayfa yok')
  }
  await ready(page)
  await page.getByRole('button', { name: 'Ana sayfaya dön' }).click()
  await expect(page).toHaveURL('/')
  await expect(page.getByRole('heading', { level: 1 })).not.toHaveText('Bu sayfa yok')
})

test('kullanıcı içeriği betik olarak çalışmaz', async ({ page, catalog, accounts, admin }) => {
  const word = unique()
  const attack = `<img src=x onerror="window.hacked=1">${word}`
  const breakout = `</script><script>window.hacked=1</script>"'><svg onload=window.hacked=1>${word}`
  const actor = await catalog.actor(attack)
  const movie = await catalog.movie({ title: attack, description: breakout, actorIds: [actor.id] })
  await admin.api.comment(movie.id, breakout)
  await accounts.asMember(page)

  await open(page, `/filmler/${movie.id}`)
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(attack)
  await expect(page.getByRole('region', { name: 'Film bilgileri' })).toContainText(breakout)
  await expect(page.getByRole('article')).toContainText(breakout)
  await page.getByLabel('Yorumun').fill(attack)
  await page.getByRole('button', { name: 'Yorumu paylaş' }).click()
  await expect(page.getByRole('article').first()).toContainText(attack)

  for (const path of ['/', `/filmler?ara=${encodeURIComponent(attack)}`, `/oyuncular/${actor.id}`]) {
    await open(page, path)
    await expect(page.getByText(word).filter({ visible: true }).first()).toBeVisible()
  }
  await page.keyboard.press('/')
  await page.getByRole('searchbox', { name: 'Film, oyuncu veya tür' }).fill(attack)
  await expect(page.getByRole('dialog').getByRole('region', { name: 'Filmler' })).toContainText(attack)
  expect(await page.evaluate(() => 'hacked' in window)).toBe(false)
  await expect(page.locator('img[src="x"], svg[onload]')).toHaveCount(0)
})

test('başlıktaki betik etiketi sayfanın nonce değerini alamaz', async ({ page, catalog }) => {
  const payload = '<script >x</script><script>window.PWNED=document.domain</script>'
  const word = unique()
  const genreIds = [(await catalog.genre()).id]
  const scripts = async (path: string) => {
    const html = await (await page.request.get(path)).text()
    return { all: html.match(/<script\b/gi)?.length, trusted: html.match(/<script\b[^>]*\bnonce=/gi)?.length }
  }
  // Karşılaştırma için aynı yapıda, zararsız kayıtlar.
  const cleanActor = await catalog.actor()
  const clean = await catalog.movie({ actorIds: [cleanActor.id] })
  const expected = [await scripts('/'), await scripts(`/filmler?ara=${encodeURIComponent(clean.title)}`), await scripts(`/filmler/${clean.id}`), await scripts(`/oyuncular/${cleanActor.id}`)]
  expect(expected[2]!.trusted).toBeGreaterThan(0)

  const actor = await catalog.actor(`${payload}${word}`)
  const movie = await catalog.movie({ title: `${payload}${word}`, description: payload, genreIds, actorIds: [actor.id] })
  const paths = ['/', `/filmler?ara=${word}`, `/filmler/${movie.id}`, `/oyuncular/${actor.id}`]
  for (const [index, path] of paths.entries()) {
    await open(page, path)
    await expect(page.getByText(`${payload}${word}`).filter({ visible: true }).first(), path).toBeVisible()
    expect(await page.evaluate(() => (window as { PWNED?: string }).PWNED), path).toBeUndefined()
    expect(await scripts(path), path).toEqual(expected[index])
  }
})

test('sayfalar satır içi betiğe yalnızca nonce ile izin verir', async ({ page }) => {
  const first = await page.request.get('/filmler')
  const second = await page.request.get('/filmler')
  const nonce = (response: typeof first) => /script-src [^;]*'nonce-([^']+)'/.exec(response.headers()['content-security-policy'] ?? '')?.[1]
  expect(nonce(first)).toBeTruthy()
  expect(nonce(first)).not.toBe(nonce(second))
  expect(first.headers()['content-security-policy']).not.toMatch(/script-src[^;]*unsafe/)
  expect(first.headers()['x-content-type-options']).toBe('nosniff')
})

test('backend\'in iç uçları dışarı açılmaz', async ({ page }) => {
  for (const path of ['/actuator/health', '/actuator', '/api/%2e%2e/actuator/health', '/media/%2e%2e/actuator/health']) {
    expect((await page.request.get(path)).status(), path).toBe(404)
  }
})
