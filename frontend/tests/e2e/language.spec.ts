import type { Page } from '@playwright/test'
import { choosePreference, en, expect, open, PASSWORD, preferenceCookie, ready, test, tr, unique } from './support/fixtures'

const MESSAGES = { en, tr }
type Language = keyof typeof MESSAGES
type Messages = { [key: string]: string | Messages }

const values = (messages: Messages): string[] =>
  Object.values(messages).flatMap(value => (typeof value === 'string' ? value.split('|').map(form => form.trim()) : values(value)))
const keys = (messages: Messages, prefix = ''): string[] =>
  Object.entries(messages).flatMap(([key, value]) => (typeof value === 'string' ? [prefix + key] : keys(value, `${prefix}${key}.`)))
const escape = (text: string) => text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
/** "Added {name}." becomes a pattern that matches every filled-in version. */
const pattern = (text: string) => new RegExp(`^${text.split(/\{\w+\}/).map(escape).join('.+')}$`, 's')
const hasWords = (text: string) => /\p{L}{2}/u.test(text.replace(/\{\w+\}/g, ''))

/** Everything a visitor can read or hear, piece by piece. */
const readable = (page: Page) => page.evaluate(() => {
  const found: string[] = [document.title]
  const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_ELEMENT | NodeFilter.SHOW_TEXT)
  for (let node = walker.nextNode(); node; node = walker.nextNode()) {
    if (node instanceof Element) {
      for (const name of ['aria-label', 'placeholder', 'title', 'alt']) {
        found.push(node.getAttribute(name) ?? '')
      }
    }
    else if (!node.parentElement?.closest('script, style, noscript, template, dialog:not([open])')) {
      found.push(node.textContent ?? '')
    }
  }
  return [...new Set(found.map(text => text.replace(/\s+/g, ' ').trim()).filter(Boolean))]
})

test.describe('choosing the language', () => {
  /** A first visit: detecting a language may leave a cookie, which must not reach the next request. */
  const ssr = async (baseURL: string, headers: Record<string, string>, path = '/login') => (await fetch(baseURL + path, { headers })).text()
  const expectLanguage = (html: string, language: Language) => {
    expect(html).toMatch(new RegExp(`<html[^>]* lang="${language}"`))
    expect(html).toContain(`<title>${MESSAGES[language].auth.login} | CineVerse</title>`)
  }

  test('follows the browser, with English for everything unknown', async ({ baseURL }) => {
    for (const [header, language] of [['tr-TR,tr;q=0.9,en;q=0.5', 'tr'], ['en-GB,en;q=0.9,tr;q=0.3', 'en'], ['de-DE,de;q=0.9', 'en'], ['*', 'en']] as const) {
      expectLanguage(await ssr(baseURL!, { 'Accept-Language': header }), language)
    }
  })

  test('the cookie wins over the browser, unless it is nonsense', async ({ baseURL }) => {
    expectLanguage(await ssr(baseURL!, { 'Accept-Language': 'en', 'Cookie': 'cineverse_locale=tr' }), 'tr')
    expectLanguage(await ssr(baseURL!, { 'Accept-Language': 'tr', 'Cookie': 'cineverse_locale=en' }), 'en')
    expectLanguage(await ssr(baseURL!, { 'Accept-Language': 'tr', 'Cookie': 'cineverse_locale=xx' }), 'tr')
  })

  test('share cards carry the language', async ({ baseURL }) => {
    for (const language of ['en', 'tr'] as const) {
      const html = await ssr(baseURL!, { Cookie: `cineverse_locale=${language}` }, '/movies')
      expect(html).toContain(`<meta property="og:title" content="${MESSAGES[language].movies.allTitle}">`)
      expect(html).toContain(`<meta property="og:locale" content="${language === 'tr' ? 'tr_TR' : 'en_US'}">`)
    }
  })

  test('the rendered page is not replaced by another language in the browser', async ({ browser }) => {
    const context = await browser.newContext({ locale: 'tr-TR' })
    const page = await context.newPage()
    const changes: string[] = []
    await page.exposeFunction('languageChanged', (language: string) => changes.push(language))
    await page.addInitScript(() => new MutationObserver(() =>
      (window as unknown as { languageChanged: (language: string) => void }).languageChanged(document.documentElement.lang),
    ).observe(document, { subtree: true, attributes: true, attributeFilter: ['lang'] }))
    await open(page, '/login')
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(tr.auth.login)
    expect(changes.filter(language => language !== 'tr')).toEqual([])
    await context.close()
  })
})

test('switching keeps the page and the typed text, and is remembered', async ({ page }) => {
  await open(page, '/register?next=/movies')
  await page.getByLabel(en.auth.firstName).fill('Alice')
  await page.getByLabel(en.auth.password, { exact: true }).fill('half-typed')

  await choosePreference(page, en, 'Türkçe')

  await expect(page).toHaveURL('/register?next=/movies')
  await expect(page.locator('html')).toHaveAttribute('lang', 'tr')
  await expect(page).toHaveTitle(`${tr.auth.register} | CineVerse`)
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(tr.auth.register)
  await expect(page.getByLabel(tr.auth.firstName, { exact: true })).toHaveValue('Alice')
  await expect(page.getByLabel(tr.auth.password, { exact: true })).toHaveValue('half-typed')

  await page.reload()
  await ready(page)
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(tr.auth.register)
  await choosePreference(page, tr, 'English')
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(en.auth.register)
})

test('dates, numbers and results follow, entered content does not', async ({ page, catalog, accounts }) => {
  const movie = await catalog.movie({ releaseDate: '1999-12-31', rating: 8.4, description: 'Entered in English.' })
  await accounts.asMember(page)
  await open(page, `/movies/${movie.id}`)
  const details = (messages: typeof en) => page.getByRole('region', { name: messages.movie.details })
  await expect(details(en)).toContainText('December 31, 1999')
  await page.getByLabel(en.comments.label).fill('Not finished')

  await choosePreference(page, en, 'Türkçe')

  await expect(details(tr)).toContainText('31 Aralık 1999')
  await expect(details(tr)).toContainText('8,4')
  await expect(details(tr)).toContainText('Entered in English.')
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(movie.title)
  await expect(page.getByLabel(tr.comments.label)).toHaveValue('Not finished')
})

test('errors of the server arrive in the language of the page', async ({ page, context, baseURL, problems }) => {
  problems.expectConsole(/status of (400|401)/)
  await context.addCookies([preferenceCookie(baseURL!, 'cineverse_locale', 'tr')])
  await open(page, '/login')
  await page.getByLabel(tr.auth.username).fill(`none-${unique()}`)
  await page.getByLabel(tr.auth.password).fill('wrong-password')
  const submit = async () => {
    const answered = page.waitForResponse('**/auth/login')
    await page.getByRole('main').getByRole('button', { name: tr.auth.login }).click()
    const response = await answered
    expect(response.headers()['content-language']).toBe('tr')
    return await response.json() as { detail: string, errors?: Record<string, string> }
  }
  const { detail } = await submit()
  await expect(page.getByRole('alert').filter({ hasText: detail })).toBeVisible()

  await page.getByLabel(tr.auth.username).fill('')
  const { errors } = await submit()
  await expect(page.getByLabel(tr.auth.username)).toHaveAccessibleDescription(errors!.username!)

  await choosePreference(page, tr, 'English')
  const answered = page.waitForResponse('**/auth/login')
  await page.getByRole('main').getByRole('button', { name: en.auth.login }).click()
  expect((await answered).headers()['content-language']).toBe('en')
})

for (const language of ['en', 'tr'] as const) {
  test(`every text is translated: ${language}`, async ({ page, context, baseURL, catalog, accounts, admin, problems }) => {
    test.setTimeout(90_000)
    problems.expectConsole(/status of 404/)
    await context.addCookies([preferenceCookie(baseURL!, 'cineverse_locale', language)])
    const word = unique()
    const genre = await catalog.genre(`G ${word}`)
    const spoken = await catalog.language(`L ${word}`)
    const actor = await catalog.actor(`A ${word}`)
    const input = { description: `D ${word}`, genreIds: [genre.id], languageIds: [spoken.id], actorIds: [actor.id] }
    const movie = await catalog.movie({ ...input, title: `M ${word}`, trailerUrl: 'https://vimeo.com/76979871' })
    await catalog.movie({ ...input, title: `N ${word}` })
    await admin.api.comment(movie.id, `C ${word}`)

    const messages = MESSAGES[language]
    const other = MESSAGES[language === 'en' ? 'tr' : 'en']
    const own = values(messages).filter(hasWords).map(pattern)
    const shared = new Set(values(messages))
    const foreign = values(other).filter(text => hasWords(text) && !shared.has(text)).map(pattern)
    const allKeys = new Set(keys(en))
    // Dates and numbers, the brand, language codes, and names entered by people.
    const date = new RegExp(`^(${process.env.E2E_ADMIN_USERNAME}, )?${language === 'en' ? '[A-Z][a-z]+ \\d+, \\d{4}' : '\\d+ \\p{Lu}\\p{L}+ \\d{4}'}$`, 'u')
    const neutral = (text: string) => !hasWords(text) || text.includes(word) || date.test(text)
      || ['CineVerse', 'tr', 'en', 'English', 'Türkçe', 'https://'].includes(text)

    const check = async (where: string) => {
      const texts = (await readable(page)).map(text => text.replace(/ \| CineVerse$/, ''))
      expect.soft(texts.filter(text => allKeys.has(text)), `${where}: message keys`).toEqual([])
      expect.soft(texts.filter(text => !neutral(text) && foreign.some(p => p.test(text)) && !own.some(p => p.test(text))), `${where}: other language`).toEqual([])
      return texts.filter(text => !neutral(text) && !own.some(p => p.test(text)))
    }
    const unknown = new Map<string, string[]>()
    const visit = async (...paths: string[]) => {
      for (const path of paths) {
        await open(page, path)
        unknown.set(path, await check(path))
      }
    }

    await visit('/', `/movies?q=${word}`, `/movies/${movie.id}`, `/actors?q=${word}`, `/actors/${actor.id}`, '/login', '/register', '/missing')
    await open(page, '/movies')
    await page.keyboard.press('/')
    await page.getByRole('searchbox', { name: messages.search.label }).fill(word)
    await expect(page.getByRole('dialog').getByRole('region', { name: messages.movies.heading, exact: true })).toBeVisible()
    unknown.set('search', await check('search'))
    await page.keyboard.press('Escape')
    await page.getByRole('button', { name: messages.preferences.title }).click()
    unknown.set('preferences', await check('preferences'))

    const member = await accounts.asMember(page)
    await open(page, '/account')
    // Names of the member are entered content.
    unknown.set('/account', (await check('/account')).filter(text => ![member.firstName, member.username, member.firstName[0]].includes(text)))

    await accounts.asAdmin(page)
    await visit('/admin/genres', '/admin/languages', '/admin/actors', '/admin/movies')
    await page.getByRole('searchbox', { name: messages.adminMovies.filter }).fill(`M ${word}`)
    await page.getByRole('button', { name: `M ${word}` }).click()
    await page.getByRole('button', { name: messages.adminMovies.delete }).click()
    await expect(page.getByRole('alertdialog')).toBeVisible()
    unknown.set('movie editor', await check('movie editor'))

    // Texts that are in no locale file were written directly into a template.
    const stray = [...unknown].flatMap(([where, texts]) => texts.map(text => `${where}: ${text}`))
      .filter(line => !/: (Genre|Language|Actor|Film) q|A short description\.$/.test(line))
    expect(stray).toEqual([])
  })
}

test('login works in Turkish from start to end', async ({ page, context, baseURL, accounts }) => {
  await context.addCookies([preferenceCookie(baseURL!, 'cineverse_locale', 'tr')])
  const member = await accounts.register()
  await open(page, '/account')
  await page.getByLabel(tr.auth.username).fill(member.username)
  await page.getByLabel(tr.auth.password).fill(PASSWORD)
  await page.getByRole('main').getByRole('button', { name: tr.auth.login }).click()
  await expect(page).toHaveURL('/account')
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(tr.account.greeting.replace('{name}', member.firstName))
})
