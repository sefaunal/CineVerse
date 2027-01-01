import type { Page } from '@playwright/test'
import { BLUE, choosePreference, CREAM, en, expect, expectPalette, open, png, preferenceCookie, ready, test } from './support/fixtures'

const scheme = (page: Page) => page.locator('html').evaluate(html => getComputedStyle(html).colorScheme)
const NEUTRAL = { light: 'rgb(255, 255, 255)', dark: 'rgb(28, 10, 18)' }

test('the server renders the chosen appearance', async ({ page }) => {
  const attribute = async (cookie?: string) => {
    const html = await (await page.request.get('/movies', { headers: cookie ? { Cookie: cookie } : {} })).text()
    return /<html[^>]*>/.exec(html)![0].match(/data-appearance="([^"]*)"/)?.[1]
  }
  expect(await attribute('cineverse_appearance=dark')).toBe('dark')
  expect(await attribute('cineverse_appearance=light')).toBe('light')
  expect(await attribute()).toBeUndefined()
  expect(await attribute('cineverse_appearance=%22%3E%3Cscript%3E')).toBeUndefined()
})

test('the first paint is right without JavaScript', async ({ browser, baseURL, catalog }) => {
  const movie = await catalog.movie({}, png(BLUE, CREAM))
  for (const [device, chosen, expected] of [['light', 'dark', 'dark'], ['dark', 'light', 'light'], ['dark', undefined, 'dark'], ['light', undefined, 'light']] as const) {
    const context = await browser.newContext({ javaScriptEnabled: false, colorScheme: device })
    if (chosen) {
      await context.addCookies([preferenceCookie(baseURL!, 'cineverse_appearance', chosen)])
    }
    const page = await context.newPage()
    await page.goto(`/movies/${movie.id}`)
    await expectPalette(page, movie.theme, expected)
    expect(await page.locator('button').first().evaluate(button => getComputedStyle(button).colorScheme)).toMatch(chosen ?? /light dark/)
    await page.goto('/login')
    await expect(page.locator('html')).toHaveCSS('background-color', NEUTRAL[expected])
    // Following the device needs no script either.
    await page.emulateMedia({ colorScheme: expected === 'dark' ? 'light' : 'dark' })
    await expect(page.locator('html')).toHaveCSS('background-color', chosen ? NEUTRAL[expected] : NEUTRAL[expected === 'dark' ? 'light' : 'dark'])
    await context.close()
  }
})

test('system mode follows the device while the page is open', async ({ page, catalog }) => {
  const movie = await catalog.movie({}, png(BLUE, CREAM))
  await open(page, `/movies/${movie.id}`)
  await expectPalette(page, movie.theme, 'light')
  await page.emulateMedia({ colorScheme: 'dark' })
  await expectPalette(page, movie.theme, 'dark')
  await page.emulateMedia({ colorScheme: 'light' })
  await expectPalette(page, movie.theme, 'light')
})

test('a choice beats the device, survives a reload and can be withdrawn', async ({ page, context, catalog }) => {
  const movie = await catalog.movie({}, png(BLUE, CREAM))
  const cookie = async () => (await context.cookies()).find(({ name }) => name === 'cineverse_appearance')?.value
  await open(page, `/movies/${movie.id}`)

  await choosePreference(page, en, en.preferences.dark)
  await expectPalette(page, movie.theme, 'dark')
  expect(await scheme(page)).toBe('dark')
  expect(await cookie()).toBe('dark')
  await page.reload()
  await ready(page)
  await expectPalette(page, movie.theme, 'dark')
  await page.getByRole('button', { name: en.preferences.title }).click()
  await expect(page.getByRole('dialog').getByRole('radio', { name: en.preferences.dark })).toBeChecked()
  await page.keyboard.press('Escape')

  await page.emulateMedia({ colorScheme: 'dark' })
  await choosePreference(page, en, en.preferences.light)
  await expectPalette(page, movie.theme, 'light')

  await choosePreference(page, en, en.preferences.system)
  await expectPalette(page, movie.theme, 'dark')
  expect(await cookie()).toBeUndefined()
})

test('the browser bar takes the colour of the page', async ({ page, catalog }) => {
  const movie = await catalog.movie({}, png(BLUE, CREAM))
  await open(page, `/movies/${movie.id}`)
  // Browsers use the first tag that matches.
  const bar = (mode: string) => page.locator(`meta[name="theme-color"][media*="${mode}"]`).first()
  await expect(bar('light')).toHaveAttribute('content', movie.theme.light.bg)
  await expect(bar('dark')).toHaveAttribute('content', movie.theme.dark.bg)
  await choosePreference(page, en, en.preferences.dark)
  await expect(bar('light')).toHaveAttribute('content', movie.theme.dark.bg)
})

test('the options work with the keyboard', async ({ page }) => {
  await open(page, '/movies')
  const opener = page.getByRole('button', { name: en.preferences.title })
  await opener.focus()
  await page.keyboard.press('Enter')
  const dialog = page.getByRole('dialog', { name: en.preferences.title })
  await dialog.getByRole('radio', { name: en.preferences.system }).focus()
  await page.keyboard.press('ArrowRight')
  await page.keyboard.press('ArrowRight')
  await expect(dialog.getByRole('radio', { name: en.preferences.dark })).toBeChecked()
  await expect(page.locator('html')).toHaveCSS('background-color', NEUTRAL.dark)
  await page.keyboard.press('Escape')
  await expect(opener).toBeFocused()
})
