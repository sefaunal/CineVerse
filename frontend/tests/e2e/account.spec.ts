import type { Page } from '@playwright/test'
import { BLUE, expect, file, open, PASSWORD, png, ready, test, unique } from './support/fixtures'

const profile = (page: Page) => page.getByRole('region', { name: 'Bilgilerin' })
const password = (page: Page) => page.getByRole('region', { name: 'Parola' })

test('ad ve e-posta değişir', async ({ page, accounts }) => {
  await accounts.asMember(page)
  await open(page, '/hesap')
  await profile(page).getByLabel('Ad', { exact: true }).fill('Defne')
  const email = `${unique()}@example.com`
  await profile(page).getByLabel('E-posta').fill(email)
  await profile(page).getByLabel('Onay için parolan').fill(PASSWORD)
  await profile(page).getByRole('button', { name: 'Bilgileri kaydet' }).click()

  await expect(profile(page).getByText('Bilgilerin kaydedildi.')).toBeVisible()
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Merhaba Defne')
  await expect(page.getByRole('link', { name: 'Hesabım, Defne' })).toBeVisible()
  await expect(profile(page).getByLabel('Onay için parolan')).toHaveValue('')
  await page.reload()
  await expect(profile(page).getByLabel('E-posta')).toHaveValue(email)
})

test('yanlış parola ve alınmış e-posta alanında bildirilir', async ({ page, accounts, problems }) => {
  problems.expectConsole(/status of (400|409)/)
  const other = await accounts.register()
  const member = await accounts.asMember(page)
  await open(page, '/hesap')
  const confirmation = profile(page).getByLabel('Onay için parolan')
  await confirmation.fill('yanlis-parola')
  await profile(page).getByRole('button', { name: 'Bilgileri kaydet' }).click()
  await expect(confirmation).toHaveAccessibleDescription(/yanlış/)
  await expect(confirmation).toBeFocused()

  await profile(page).getByLabel('E-posta').fill(other.email)
  await confirmation.fill(PASSWORD)
  await profile(page).getByRole('button', { name: 'Bilgileri kaydet' }).click()
  await expect(profile(page).getByLabel('E-posta')).toHaveAttribute('aria-invalid', 'true')
  await page.reload()
  await expect(profile(page).getByLabel('E-posta')).toHaveValue(member.email)
})

test('parola değişince öteki cihazın oturumu kapanır', async ({ page, browser, accounts }) => {
  const member = await accounts.asMember(page)
  const device = await browser.newContext()
  const devicePage = await device.newPage()
  await accounts.signIn(devicePage, member)
  await open(devicePage, '/hesap')

  await open(page, '/hesap')
  await password(page).getByLabel('Mevcut parola').fill(PASSWORD)
  await password(page).getByLabel('Yeni parola').fill('Yepyeni-Parola-2')
  await password(page).getByRole('button', { name: 'Parolayı değiştir' }).click()
  await expect(password(page).getByText('Parolan değişti.', { exact: false })).toBeVisible()
  await page.reload()
  await ready(page)
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(`Merhaba ${member.firstName}`)

  await devicePage.reload()
  await expect(devicePage).toHaveURL(/\/giris/)
  await ready(devicePage)
  await devicePage.getByLabel('Kullanıcı adı').fill(member.username)
  await devicePage.getByLabel('Parola').fill('Yepyeni-Parola-2')
  await devicePage.getByRole('button', { name: 'Giriş yap' }).click()
  await expect(devicePage).toHaveURL('/hesap')
  await device.close()
})

test('profil fotoğrafı yüklenir, bozuk dosya reddedilir', async ({ page, accounts, problems }) => {
  problems.expectConsole(/status of 415/)
  await accounts.asMember(page)
  await open(page, '/hesap')
  await page.getByLabel('Fotoğraf seç').setInputFiles(file(png(BLUE)))
  const photo = page.getByRole('img', { name: 'Profil fotoğrafın' })
  await expect.poll(() => photo.evaluate((image: HTMLImageElement) => image.naturalWidth)).toBeGreaterThan(0)
  await expect(page.getByText('Fotoğrafın değişti.')).toBeVisible()
  const saved = await photo.getAttribute('src')

  await page.getByLabel('Fotoğraf seç').setInputFiles(file(Buffer.from('resim değil')))
  await expect(profile(page).getByRole('alert').filter({ hasText: /JPEG/ })).toBeVisible()
  await expect(photo).toHaveAttribute('src', saved!)
})

test('hesap parolayla kapatılır', async ({ page, accounts, problems }) => {
  problems.expectConsole(/status of (400|401)/)
  const member = await accounts.asMember(page)
  await open(page, '/hesap')
  await page.getByRole('button', { name: 'Hesabımı kapat' }).click()
  const dialog = page.getByRole('alertdialog', { name: 'Hesabın kapatılsın mı?' })
  await dialog.getByLabel('Parolan').fill('yanlis-parola')
  await dialog.getByRole('button', { name: 'Hesabı kapat' }).click()
  await expect(dialog.getByLabel('Parolan')).toHaveAttribute('aria-invalid', 'true')
  await dialog.getByLabel('Parolan').fill(PASSWORD)
  await dialog.getByRole('button', { name: 'Hesabı kapat' }).click()
  await expect(page).toHaveURL('/')
  await expect(page.getByRole('link', { name: 'Giriş yap' })).toBeVisible()

  await open(page, '/giris')
  await page.getByLabel('Kullanıcı adı').fill(member.username)
  await page.getByLabel('Parola').fill(PASSWORD)
  await page.getByRole('button', { name: 'Giriş yap' }).click()
  await expect(page.getByRole('alert').filter({ hasText: /\S/ })).toBeVisible()
  await expect(page).toHaveURL('/giris')
})
