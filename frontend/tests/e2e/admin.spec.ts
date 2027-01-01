import type { Page } from '@playwright/test'
import { BLUE, expect, file, GREEN, open, png, ready, RED, test, unique } from './support/fixtures'

const editor = (page: Page) => page.getByRole('region', { name: /^(Film|Oyuncu) (ekle|düzenle)$/ })
const loaded = (page: Page, name: string) =>
  page.getByRole('img', { name }).evaluate((image: HTMLImageElement) => image.naturalWidth)

test.beforeEach(({ page, accounts }) => accounts.asAdmin(page))

test('film eklenir, düzenlenir ve silinir', async ({ page, catalog }) => {
  const genre = await catalog.genre()
  const language = await catalog.language()
  const actor = await catalog.actor()
  const title = `Uzak Yol ${unique()}`

  await open(page, '/yonetim')
  await expect(page).toHaveURL('/yonetim/filmler')
  await page.getByRole('button', { name: 'Film ekle' }).click()
  await expect(editor(page)).toBeFocused()
  await editor(page).getByLabel('Afiş seç').setInputFiles(file(png(RED)))
  await expect.poll(() => loaded(page, 'Seçilen görselin önizlemesi')).toBeGreaterThan(0)
  await editor(page).getByLabel('Film adı').fill(title)
  await editor(page).getByLabel('Açıklama').fill('Bir yolculuk.')
  await editor(page).getByLabel('Yayın tarihi').fill('2021-03-04')
  await editor(page).getByLabel('IMDb puanı').fill('8,4')
  await editor(page).getByLabel('Fragman adresi').fill('https://vimeo.com/76979871')
  await editor(page).getByRole('checkbox', { name: genre.name }).press('Space')
  await editor(page).getByRole('checkbox', { name: language.name }).press('Space')
  await editor(page).getByLabel('Oyuncular').fill(actor.name)
  await editor(page).getByRole('button', { name: `${actor.name} oyuncusunu ekle` }).click()
  await editor(page).getByRole('button', { name: 'Kaydet' }).click()
  await expect(editor(page).getByRole('status').filter({ hasText: `${title} eklendi.` })).toBeVisible()
  await catalog.adopt('movies', title)
  await expect(page.getByRole('row', { name: title })).toContainText('8,4')

  await editor(page).getByRole('link', { name: 'Film sayfasını aç' }).click()
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(title)
  await expect(page.getByRole('region', { name: 'Oyuncular' }).getByRole('link', { name: actor.name })).toBeVisible()
  const address = page.url()
  const poster = await page.getByRole('img', { name: `${title} afişi` }).getAttribute('src')

  // Yalnızca ad değişir; afiş kalır.
  await open(page, '/yonetim/filmler')
  await page.getByRole('searchbox', { name: 'Filmlerde ara' }).fill(title)
  await expect(page.getByRole('row')).toHaveCount(2)
  await page.getByRole('button', { name: title }).click()
  await expect(editor(page).getByLabel('IMDb puanı')).toHaveValue('8,4')
  await expect(editor(page).getByRole('checkbox', { name: genre.name })).toBeChecked()
  await editor(page).getByLabel('Film adı').fill(`${title} 2`)
  await editor(page).getByRole('button', { name: 'Kaydet' }).click()
  await expect(editor(page).getByRole('status').filter({ hasText: `${title} 2 kaydedildi.` })).toBeVisible()
  await open(page, address)
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(`${title} 2`)
  await expect(page.getByRole('img', { name: `${title} 2 afişi` })).toHaveAttribute('src', poster!)

  // Yeni afiş, eskisinin yerine geçer.
  await open(page, '/yonetim/filmler')
  await page.getByRole('searchbox', { name: 'Filmlerde ara' }).fill(title)
  await expect(page.getByRole('row')).toHaveCount(2)
  await page.getByRole('button', { name: `${title} 2` }).click()
  await editor(page).getByLabel('Afişi değiştir').setInputFiles(file(png(BLUE)))
  await editor(page).getByRole('button', { name: 'Kaydet' }).click()
  await expect(page.getByRole('img', { name: 'Kayıtlı görsel' })).not.toHaveAttribute('src', poster!)
  expect((await page.request.get(poster!)).status()).toBe(404)

  await editor(page).getByRole('button', { name: 'Filmi sil' }).click()
  await page.getByRole('alertdialog', { name: 'Film silinsin mi?' }).getByRole('button', { name: 'Filmi sil' }).click()
  await expect(page.getByRole('status').filter({ hasText: `${title} 2 silindi.` })).toBeVisible()
  await expect(page.getByRole('row')).toHaveCount(0)
  expect((await page.request.get(address)).status()).toBe(404)
})

test('eksik film kaydedilmez, hatalar alanlarda görünür', async ({ page, problems }) => {
  problems.expectConsole(/status of 400/)
  await open(page, '/yonetim/filmler')
  await page.getByRole('button', { name: 'Film ekle' }).click()
  await editor(page).getByLabel('IMDb puanı').fill('iyi')
  await editor(page).getByRole('button', { name: 'Kaydet' }).click()
  for (const label of ['Film adı', 'Açıklama', 'Yayın tarihi', 'IMDb puanı']) {
    await expect(editor(page).getByLabel(label)).toHaveAttribute('aria-invalid', 'true')
  }
})

test('oyuncu eklenir, fotoğrafı korunur, filmdeyken silinemez', async ({ page, catalog, problems }) => {
  problems.expectConsole(/status of 409/)
  const name = `Zeynep ${unique()}`
  await open(page, '/yonetim/oyuncular')
  await page.getByRole('button', { name: 'Oyuncu ekle' }).click()
  await editor(page).getByLabel('Fotoğraf seç').setInputFiles(file(png(GREEN)))
  await editor(page).getByLabel('Ad soyad').fill(name)
  await editor(page).getByRole('radio', { name: 'Kadın' }).press('Space')
  await editor(page).getByRole('button', { name: 'Kaydet' }).click()
  await expect(editor(page).getByRole('status')).toHaveText(`${name} eklendi.`)
  await catalog.adopt('actors', name)
  const photo = await page.getByRole('img', { name: 'Kayıtlı görsel' }).getAttribute('src')

  await editor(page).getByText('Diğer', { exact: true }).click()
  await editor(page).getByRole('button', { name: 'Kaydet' }).click()
  await expect(editor(page).getByRole('status')).toHaveText(`${name} kaydedildi.`)
  await expect(page.getByRole('img', { name: 'Kayıtlı görsel' })).toHaveAttribute('src', photo!)

  const { items } = await catalog.api.get<{ items: { id: string }[] }>(`/actors?q=${encodeURIComponent(name)}`)
  const movie = await catalog.movie({ actorIds: [items[0]!.id] })
  const dialog = page.getByRole('alertdialog', { name: 'Oyuncu silinsin mi?' })
  await editor(page).getByRole('button', { name: 'Oyuncuyu sil' }).click()
  await dialog.getByRole('button', { name: 'Oyuncuyu sil' }).click()
  await expect(dialog.getByRole('alert')).toContainText(/film/)

  await catalog.api.send('DELETE', `/admin/movies/${movie.id}`)
  await dialog.getByRole('button', { name: 'Oyuncuyu sil' }).click()
  await expect(dialog).toBeHidden()
  await expect(page.getByRole('status').filter({ hasText: `${name} silindi.` })).toBeVisible()
  expect((await page.request.get(photo!)).status()).toBe(404)
})

for (const [path, kind] of [['/yonetim/turler', 'genres'], ['/yonetim/diller', 'languages']] as const) {
  test(`${path}: ekleme, ad değiştirme, kullanılanı silememe`, async ({ page, catalog, problems }) => {
    problems.expectConsole(/status of 409/)
    const name = `Deneme ${unique()}`
    await open(page, path)
    await page.getByLabel(/^Yeni (tür|dil)$/).fill(name)
    await page.getByRole('button', { name: 'Ekle' }).click()
    await expect(page.getByRole('main').getByRole('status')).toHaveText(`${name} eklendi.`)

    await page.getByRole('button', { name: `Düzenle: ${name}` }).click()
    const field = page.getByLabel(`${name} için yeni ad`)
    await expect(field).toBeFocused()
    await field.fill(`${name} B`)
    await field.press('Enter')
    await expect(page.getByRole('main').getByRole('status')).toHaveText(`${name} B kaydedildi.`)
    await catalog.adopt(kind, `${name} B`)

    await page.getByLabel(/^Yeni (tür|dil)$/).fill(`${name} b`.toUpperCase())
    await page.getByRole('button', { name: 'Ekle' }).click()
    await expect(page.getByLabel(/^Yeni (tür|dil)$/)).toHaveAccessibleDescription(/zaten var/)

    const term = (await catalog.api.get<{ id: string, name: string }[]>(`/${kind}`)).find(item => item.name === `${name} B`)!
    const movie = await catalog.movie(kind === 'genres' ? { genreIds: [term.id] } : { languageIds: [term.id] })
    const dialog = page.getByRole('alertdialog', { name: `${name} B silinsin mi?` })
    await page.getByRole('button', { name: `${name} B sil` }).click()
    await dialog.getByRole('button', { name: 'Sil' }).click()
    await expect(dialog.getByRole('alert')).toContainText(/film/)

    await catalog.api.send('DELETE', `/admin/movies/${movie.id}`)
    await dialog.getByRole('button', { name: 'Sil' }).click()
    await expect(page.getByRole('main').getByRole('status')).toHaveText(`${name} B silindi.`)
    await expect(page.getByText(`${name} B`, { exact: true })).toHaveCount(0)
  })
}

test('engellenen üyenin açık oturumu düşer', async ({ page, browser, catalog, accounts, problems }) => {
  problems.expectConsole(/status of 401/)
  const movie = await catalog.movie()
  const context = await browser.newContext()
  const memberPage = await context.newPage()
  const member = await accounts.asMember(memberPage)
  await open(memberPage, `/filmler/${movie.id}`)

  await open(page, '/yonetim/uyeler')
  await page.getByRole('searchbox', { name: 'Üyelerde ara' }).fill(member.username)
  const row = page.getByRole('listitem').filter({ hasText: member.email })
  await row.getByRole('button', { name: `${member.username}: engelle` }).click()
  await page.getByRole('alertdialog', { name: 'Üye engellensin mi?' }).getByRole('button', { name: 'Engelle' }).click()
  await expect(row).toContainText('üye, engelli', { ignoreCase: true })

  await memberPage.getByLabel('Yorumun').fill('Hâlâ buradayım')
  await memberPage.getByRole('button', { name: 'Yorumu paylaş' }).click()
  await expect(memberPage.getByRole('region', { name: 'Sen ne düşündün?' }).getByRole('link', { name: 'Giriş yap' })).toBeVisible()
  await expect(memberPage.getByText('Hâlâ buradayım')).toHaveCount(0)
  await context.close()

  await row.getByRole('button', { name: `${member.username}: hesabı aç` }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: 'Hesabı aç' }).click()
  await expect(row).toContainText('üye, etkin', { ignoreCase: true })
})

test('yönetici kendini engelleyemez', async ({ page }) => {
  await open(page, '/yonetim/uyeler')
  await page.getByRole('searchbox', { name: 'Üyelerde ara' }).fill(process.env.E2E_ADMIN_USERNAME!)
  const row = page.getByRole('listitem').filter({ hasText: 'Bu sensin' })
  await expect(row).toBeVisible()
  await expect(row.getByRole('button')).toHaveCount(0)
})

test('panel yeniden yüklendiğinde de açılır', async ({ page }) => {
  for (const [path, heading] of [['filmler', 'Filmler'], ['oyuncular', 'Oyuncular'], ['turler', 'Türler'], ['diller', 'Diller'], ['uyeler', 'Üyeler']]) {
    await open(page, `/yonetim/${path}`)
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(heading!)
    await page.reload()
    await ready(page)
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(heading!)
  }
})
