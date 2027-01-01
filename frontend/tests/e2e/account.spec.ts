import type { Page } from '@playwright/test'
import { BLUE, expect, file, open, PASSWORD, png, ready, test, unique } from './support/fixtures'

const profile = (page: Page) => page.getByRole('region', { name: 'Your details' })
const password = (page: Page) => page.getByRole('region', { name: 'Password' })

test('name and email can be changed', async ({ page, accounts }) => {
  await accounts.asMember(page)
  await open(page, '/account')
  await profile(page).getByLabel('First name').fill('Daphne')
  const email = `${unique()}@example.com`
  await profile(page).getByLabel('Email').fill(email)
  await profile(page).getByLabel('Your password, to confirm').fill(PASSWORD)
  await profile(page).getByRole('button', { name: 'Save details' }).click()

  await expect(profile(page).getByText('Your details are saved.')).toBeVisible()
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Hello Daphne')
  await expect(page.getByRole('link', { name: 'My account, Daphne' })).toBeVisible()
  await expect(profile(page).getByLabel('Your password, to confirm')).toHaveValue('')
  await page.reload()
  await expect(profile(page).getByLabel('Email')).toHaveValue(email)
})

test('a wrong password and a taken email are reported at the field', async ({ page, accounts, problems }) => {
  problems.expectConsole(/status of (400|409)/)
  const other = await accounts.register()
  const member = await accounts.asMember(page)
  await open(page, '/account')
  const confirmation = profile(page).getByLabel('Your password, to confirm')
  await confirmation.fill('wrong-password')
  await profile(page).getByRole('button', { name: 'Save details' }).click()
  await expect(confirmation).toHaveAccessibleDescription(/wrong/i)
  await expect(confirmation).toBeFocused()

  await profile(page).getByLabel('Email').fill(other.email)
  await confirmation.fill(PASSWORD)
  await profile(page).getByRole('button', { name: 'Save details' }).click()
  await expect(profile(page).getByLabel('Email')).toHaveAttribute('aria-invalid', 'true')
  await page.reload()
  await expect(profile(page).getByLabel('Email')).toHaveValue(member.email)
})

test('changing the password logs the other device out', async ({ page, browser, accounts }) => {
  const member = await accounts.asMember(page)
  const device = await browser.newContext()
  const devicePage = await device.newPage()
  await accounts.signIn(devicePage, member)
  await open(devicePage, '/account')

  await open(page, '/account')
  await password(page).getByLabel('Current password').fill(PASSWORD)
  await password(page).getByLabel('New password').fill('Brand-New-Pass-2')
  await password(page).getByRole('button', { name: 'Change password' }).click()
  await expect(password(page).getByText('Your password is changed.', { exact: false })).toBeVisible()
  await page.reload()
  await ready(page)
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(`Hello ${member.firstName}`)

  await devicePage.reload()
  await expect(devicePage).toHaveURL(/\/login/)
  await ready(devicePage)
  await devicePage.getByLabel('User name').fill(member.username)
  await devicePage.getByLabel('Password').fill('Brand-New-Pass-2')
  await devicePage.getByRole('button', { name: 'Log in' }).click()
  await expect(devicePage).toHaveURL('/account')
  await device.close()
})

test('a profile photo is uploaded, a broken file is refused', async ({ page, accounts, problems }) => {
  problems.expectConsole(/status of 415/)
  await accounts.asMember(page)
  await open(page, '/account')
  await page.getByLabel('Choose photo').setInputFiles(file(png(BLUE)))
  const photo = page.getByRole('img', { name: 'Your profile photo' })
  await expect.poll(() => photo.evaluate((image: HTMLImageElement) => image.naturalWidth)).toBeGreaterThan(0)
  await expect(page.getByText('Your photo is updated.')).toBeVisible()
  const saved = await photo.getAttribute('src')

  await page.getByLabel('Choose photo').setInputFiles(file(Buffer.from('not an image')))
  await expect(profile(page).getByRole('alert').filter({ hasText: /JPEG/ })).toBeVisible()
  await expect(photo).toHaveAttribute('src', saved!)
})

test('the account is closed with the password', async ({ page, accounts, problems }) => {
  problems.expectConsole(/status of (400|401)/)
  const member = await accounts.asMember(page)
  await open(page, '/account')
  await page.getByRole('button', { name: 'Close my account' }).click()
  const dialog = page.getByRole('alertdialog', { name: 'Close your account?' })
  await dialog.getByLabel('Your password').fill('wrong-password')
  await dialog.getByRole('button', { name: 'Close account' }).click()
  await expect(dialog.getByLabel('Your password')).toHaveAttribute('aria-invalid', 'true')
  await dialog.getByLabel('Your password').fill(PASSWORD)
  await dialog.getByRole('button', { name: 'Close account' }).click()
  await expect(page).toHaveURL('/')
  await expect(page.getByRole('link', { name: 'Log in' })).toBeVisible()

  await open(page, '/login')
  await page.getByLabel('User name').fill(member.username)
  await page.getByLabel('Password').fill(PASSWORD)
  await page.getByRole('button', { name: 'Log in' }).click()
  await expect(page.getByRole('alert').filter({ hasText: /\S/ })).toBeVisible()
  await expect(page).toHaveURL('/login')
})
