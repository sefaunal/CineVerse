import { expect, open, PASSWORD, ready, test, unique } from './support/fixtures'

test('registration, login and logout', async ({ page }) => {
  const username = `member-${unique()}`
  await open(page, '/')
  await page.getByRole('link', { name: 'Log in' }).click()
  await page.getByRole('link', { name: 'Sign up' }).click()
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Sign up')
  await page.getByLabel('First name').fill('Jane')
  await page.getByLabel('Last name').fill('Doe')
  await page.getByLabel('User name').fill(username)
  await page.getByLabel('Email').fill(`${username}@example.com`)
  await page.getByLabel('Password').fill(PASSWORD)
  await page.getByRole('button', { name: 'Create account' }).click()

  await expect(page.getByRole('status').filter({ hasText: 'Your account is ready' })).toBeVisible()
  await page.getByLabel('User name').fill(username)
  await page.getByLabel('Password').fill(PASSWORD)
  await page.getByLabel('Password').press('Enter')

  await expect(page).toHaveURL('/')
  await page.getByRole('link', { name: 'My account, Jane' }).click()
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Hello Jane')
  await page.reload()
  await ready(page)
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Hello Jane')

  await page.getByRole('button', { name: 'Log out' }).click()
  await expect(page).toHaveURL('/')
  await expect(page.getByRole('link', { name: 'Log in' })).toBeVisible()
  await page.goto('/account')
  await expect(page).toHaveURL(/\/login\?next=/)
})

test('a wrong password and an unknown account give the same message', async ({ page, accounts, problems }) => {
  problems.expectConsole(/status of 401/)
  const member = await accounts.register()
  await open(page, '/login')
  const messages: string[] = []
  for (const username of [member.username, `none-${unique()}`]) {
    await page.getByLabel('User name').fill(username)
    await page.getByLabel('Password').fill('wrong-password')
    const answered = page.waitForResponse('**/auth/login')
    await page.getByRole('button', { name: 'Log in' }).click()
    expect((await answered).status()).toBe(401)
    const alert = page.getByRole('alert').filter({ hasText: /\S/ })
    await expect(alert).toBeVisible()
    messages.push(await alert.innerText())
  }
  expect(messages[0]).toBe(messages[1])
  await expect(page).toHaveURL('/login')
})

test('registration errors appear next to their fields', async ({ page, accounts, problems }) => {
  problems.expectConsole(/status of (400|409)/)
  const member = await accounts.register()
  await open(page, '/register')
  await page.getByRole('button', { name: 'Create account' }).click()
  for (const label of ['First name', 'Last name', 'User name', 'Email', 'Password']) {
    await expect(page.getByLabel(label, { exact: true })).toHaveAttribute('aria-invalid', 'true')
  }
  await expect(page.getByLabel('First name')).toBeFocused()

  await page.getByLabel('First name').fill('Alice')
  await page.getByLabel('Last name').fill('Doe')
  await page.getByLabel('User name').fill(member.username.toUpperCase())
  await page.getByLabel('Email').fill(`${unique()}@example.com`)
  await page.getByLabel('Password').fill(PASSWORD)
  await page.getByRole('button', { name: 'Create account' }).click()
  await expect(page.getByLabel('User name')).toHaveAccessibleDescription(/taken/i)
  await expect(page.getByLabel('Email')).not.toHaveAttribute('aria-invalid')
})

test('login returns to the page the visitor came from', async ({ page, accounts }) => {
  const member = await accounts.register()
  await page.goto('/account')
  await ready(page)
  await expect(page).toHaveURL(/\/login\?next=/)
  await page.getByLabel('User name').fill(member.username)
  await page.getByLabel('Password').fill(PASSWORD)
  await page.getByRole('button', { name: 'Log in' }).click()
  await expect(page).toHaveURL('/account')
})

for (const target of ['//evil.example', 'https://evil.example/x', '/\\evil.example', '/\t/evil.example', 'javascript:alert(1)']) {
  test(`the login link cannot lead off the site: ${JSON.stringify(target)}`, async ({ page, accounts }) => {
    const member = await accounts.register()
    const outside: string[] = []
    await page.route(url => url.hostname.endsWith('evil.example'), (route) => {
      outside.push(route.request().url())
      return route.abort()
    })
    await open(page, `/login?next=${encodeURIComponent(target)}`)
    await page.getByLabel('User name').fill(member.username)
    await page.getByLabel('Password').fill(PASSWORD)
    await page.getByRole('button', { name: 'Log in' }).click()
    await expect(page).toHaveURL('/')

    // The server side redirect for someone already logged in has to be safe as well.
    const response = await page.request.get(`/login?next=${encodeURIComponent(target)}`, { maxRedirects: 0 })
    expect(response.status()).toBe(302)
    expect(response.headers().location).toBe('/')
    expect(outside).toEqual([])
  })
}

test('remember me keeps the login after the browser is closed', async ({ page, context, accounts }) => {
  const member = await accounts.register()
  await open(page, '/login')
  await page.getByLabel('User name').fill(member.username)
  await page.getByLabel('Password').fill(PASSWORD)
  await page.getByLabel('Remember me').check()
  await page.getByRole('button', { name: 'Log in' }).click()
  await expect(page).toHaveURL('/')

  const lasting = (await context.cookies()).filter(cookie => cookie.expires > 0)
  await context.clearCookies()
  await context.addCookies(lasting)
  await open(page, '/account')
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(`Hello ${member.firstName}`)
})

test('a form sent before the page is ready keeps the password out of the address', async ({ browser, accounts }) => {
  const member = await accounts.register()
  // Same situation as pressing "Log in" on a slow connection, before the scripts arrive.
  const context = await browser.newContext({ javaScriptEnabled: false })
  const page = await context.newPage()
  const requested: string[] = []
  page.on('request', request => requested.push(request.url()))
  await page.goto('/login')
  await page.getByLabel('User name').fill(member.username)
  await page.getByLabel('Password').fill(PASSWORD)
  // The button may be disabled at that moment, but even in the worst case the password has to stay in the body.
  const submitted = page.waitForRequest(request => request.isNavigationRequest())
  await page.getByLabel('Password').evaluate((input: HTMLInputElement) => input.form!.submit())
  await submitted
  await page.waitForLoadState()
  expect(requested.filter(url => url.includes(PASSWORD)), 'password in the address').toEqual([])
  expect(page.url()).not.toContain(PASSWORD)
  await context.close()
})
