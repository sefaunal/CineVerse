import { expect, open, PASSWORD, ready, test, unique } from './support/fixtures'

test('kayıt, giriş ve çıkış', async ({ page }) => {
  const username = `uye-${unique()}`
  await open(page, '/')
  await page.getByRole('link', { name: 'Giriş yap' }).click()
  await page.getByRole('link', { name: 'Kayıt ol' }).click()
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Kayıt ol')
  await page.getByLabel('Ad', { exact: true }).fill('Zeynep')
  await page.getByLabel('Soyad').fill('Kaya')
  await page.getByLabel('Kullanıcı adı').fill(username)
  await page.getByLabel('E-posta').fill(`${username}@example.com`)
  await page.getByLabel('Parola').fill(PASSWORD)
  await page.getByRole('button', { name: 'Hesap oluştur' }).click()

  await expect(page.getByRole('status').filter({ hasText: 'Hesabın hazır' })).toBeVisible()
  await page.getByLabel('Kullanıcı adı').fill(username)
  await page.getByLabel('Parola').fill(PASSWORD)
  await page.getByLabel('Parola').press('Enter')

  await expect(page).toHaveURL('/')
  await page.getByRole('link', { name: 'Hesabım, Zeynep' }).click()
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Merhaba Zeynep')
  await page.reload()
  await ready(page)
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Merhaba Zeynep')

  await page.getByRole('button', { name: 'Çıkış yap' }).click()
  await expect(page).toHaveURL('/')
  await expect(page.getByRole('link', { name: 'Giriş yap' })).toBeVisible()
  await page.goto('/hesap')
  await expect(page).toHaveURL(/\/giris\?donus=/)
})

test('yanlış parola ve olmayan hesap aynı mesajı verir', async ({ page, accounts, problems }) => {
  problems.expectConsole(/status of 401/)
  const member = await accounts.register()
  await open(page, '/giris')
  const messages: string[] = []
  for (const username of [member.username, `yok-${unique()}`]) {
    await page.getByLabel('Kullanıcı adı').fill(username)
    await page.getByLabel('Parola').fill('yanlis-parola')
    const answered = page.waitForResponse('**/auth/login')
    await page.getByRole('button', { name: 'Giriş yap' }).click()
    expect((await answered).status()).toBe(401)
    const alert = page.getByRole('alert').filter({ hasText: /\S/ })
    await expect(alert).toBeVisible()
    messages.push(await alert.innerText())
  }
  expect(messages[0]).toBe(messages[1])
  await expect(page).toHaveURL('/giris')
})

test('kayıt hataları alanların yanında görünür', async ({ page, accounts, problems }) => {
  problems.expectConsole(/status of (400|409)/)
  const member = await accounts.register()
  await open(page, '/kayit')
  await page.getByRole('button', { name: 'Hesap oluştur' }).click()
  for (const label of ['Ad', 'Soyad', 'Kullanıcı adı', 'E-posta', 'Parola']) {
    await expect(page.getByLabel(label, { exact: true })).toHaveAttribute('aria-invalid', 'true')
  }
  await expect(page.getByLabel('Ad', { exact: true })).toBeFocused()

  await page.getByLabel('Ad', { exact: true }).fill('Ayşe')
  await page.getByLabel('Soyad').fill('Kaya')
  await page.getByLabel('Kullanıcı adı').fill(member.username.toUpperCase())
  await page.getByLabel('E-posta').fill(`${unique()}@example.com`)
  await page.getByLabel('Parola').fill(PASSWORD)
  await page.getByRole('button', { name: 'Hesap oluştur' }).click()
  await expect(page.getByLabel('Kullanıcı adı')).toHaveAccessibleDescription(/alınmış/)
  await expect(page.getByLabel('E-posta')).not.toHaveAttribute('aria-invalid')
})

test('girişten sonra gelinen sayfaya dönülür', async ({ page, accounts }) => {
  const member = await accounts.register()
  await page.goto('/hesap')
  await ready(page)
  await expect(page).toHaveURL(/\/giris\?donus=/)
  await page.getByLabel('Kullanıcı adı').fill(member.username)
  await page.getByLabel('Parola').fill(PASSWORD)
  await page.getByRole('button', { name: 'Giriş yap' }).click()
  await expect(page).toHaveURL('/hesap')
})

for (const target of ['//evil.example', 'https://evil.example/x', '/\\evil.example', '/\t/evil.example', 'javascript:alert(1)']) {
  test(`giriş bağlantısı siteden dışarı çıkaramaz: ${JSON.stringify(target)}`, async ({ page, accounts }) => {
    const member = await accounts.register()
    const outside: string[] = []
    await page.route(url => url.hostname.endsWith('evil.example'), (route) => {
      outside.push(route.request().url())
      return route.abort()
    })
    await open(page, `/giris?donus=${encodeURIComponent(target)}`)
    await page.getByLabel('Kullanıcı adı').fill(member.username)
    await page.getByLabel('Parola').fill(PASSWORD)
    await page.getByRole('button', { name: 'Giriş yap' }).click()
    await expect(page).toHaveURL('/')

    // Zaten giriş yapmış biri için sunucunun yönlendirmesi de güvenli olmalı.
    const response = await page.request.get(`/giris?donus=${encodeURIComponent(target)}`, { maxRedirects: 0 })
    expect(response.status()).toBe(302)
    expect(response.headers().location).toBe('/')
    expect(outside).toEqual([])
  })
}

test('beni hatırla, tarayıcı kapanınca da oturumu korur', async ({ page, context, accounts }) => {
  const member = await accounts.register()
  await open(page, '/giris')
  await page.getByLabel('Kullanıcı adı').fill(member.username)
  await page.getByLabel('Parola').fill(PASSWORD)
  await page.getByLabel('Beni hatırla').check()
  await page.getByRole('button', { name: 'Giriş yap' }).click()
  await expect(page).toHaveURL('/')

  const lasting = (await context.cookies()).filter(cookie => cookie.expires > 0)
  await context.clearCookies()
  await context.addCookies(lasting)
  await open(page, '/hesap')
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(`Merhaba ${member.firstName}`)
})

test('sayfa hazır olmadan gönderilen form parolayı adrese yazmaz', async ({ browser, accounts }) => {
  const member = await accounts.register()
  // Yavaş bağlantıda betikler gelmeden "Giriş yap"a basan kullanıcıyla aynı durum.
  const context = await browser.newContext({ javaScriptEnabled: false })
  const page = await context.newPage()
  const requested: string[] = []
  page.on('request', request => requested.push(request.url()))
  await page.goto('/giris')
  await page.getByLabel('Kullanıcı adı').fill(member.username)
  await page.getByLabel('Parola').fill(PASSWORD)
  // Düğme o sırada kapalı olsa da form yerel olarak gönderilebilir; en kötü durumda bile parola gövdede kalmalı.
  const submitted = page.waitForRequest(request => request.isNavigationRequest())
  await page.getByLabel('Parola').evaluate((input: HTMLInputElement) => input.form!.submit())
  await submitted
  await page.waitForLoadState()
  expect(requested.filter(url => url.includes(PASSWORD)), 'parola adreste').toEqual([])
  expect(page.url()).not.toContain(PASSWORD)
  await context.close()
})
