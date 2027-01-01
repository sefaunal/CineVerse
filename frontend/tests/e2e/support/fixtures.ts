import type { Cookie, Page } from '@playwright/test'
import type { Theme } from '../../../shared/types/api'
import { test as base, expect } from '@playwright/test'
import en from '../../../i18n/locales/en.json' with { type: 'json' }
import tr from '../../../i18n/locales/tr.json' with { type: 'json' }
import { Api, Catalog, unique } from './api'

export { expect } from '@playwright/test'
export { file, unique } from './api'
export * from './png'
export { en, tr }

export const PASSWORD = 'Sample-Pass-1'
const adminUsername = process.env.E2E_ADMIN_USERNAME ?? ''
const adminPassword = process.env.E2E_ADMIN_PASSWORD ?? ''

export interface Member {
  username: string
  email: string
  firstName: string
}

interface Problems {
  /** A console error the test causes on purpose, such as 401 for a wrong password. */
  expectConsole: (pattern: RegExp) => void
}

interface Accounts {
  register: () => Promise<Member>
  /** Opens the page as this member; the login form has its own tests. */
  signIn: (page: Page, member: Member) => Promise<void>
  /** Creates a new member and opens the page in their session. */
  asMember: (page: Page) => Promise<Member>
  asAdmin: (page: Page) => Promise<void>
}

export const test = base.extend<
  { problems: Problems, catalog: Catalog, accounts: Accounts },
  { admin: { api: Api, cookies: Cookie[] } }
>({
  // The administrator logs in once per run.
  admin: [async ({ playwright }, use, { project }) => {
    const context = await playwright.request.newContext({ baseURL: project.use.baseURL })
    const api = new Api(context)
    expect(adminUsername && adminPassword, 'E2E_ADMIN_USERNAME and E2E_ADMIN_PASSWORD have to be set').toBeTruthy()
    await api.login(adminUsername, adminPassword)
    await use({ api, cookies: (await context.storageState()).cookies as Cookie[] })
    await context.dispose()
  }, { scope: 'worker' }],

  catalog: async ({ admin }, use) => {
    const catalog = new Catalog(admin.api)
    await use(catalog)
    await catalog.cleanUp()
  },

  accounts: async ({ playwright, admin, baseURL }, use) => {
    const register = async () => {
      const username = `member-${unique()}`
      const member = { username, email: `${username}@example.com`, firstName: 'Alice' }
      // Registrations are limited per address; with NUXT_TRUST_PROXY on, every member comes from a separate one.
      const address = `198.18.${Math.floor(Math.random() * 256)}.${Math.floor(Math.random() * 254) + 1}`
      const context = await playwright.request.newContext({ baseURL, extraHTTPHeaders: { 'X-Forwarded-For': address } })
      const response = await new Api(context).send('POST', '/auth/register', { data: { ...member, lastName: 'Smith', password: PASSWORD } })
      expect(response.status(), await response.text()).toBe(201)
      await context.dispose()
      return member
    }
    const signIn = async (page: Page, member: Member) => {
      await new Api(page.request).login(member.username, PASSWORD)
    }
    await use({
      register,
      signIn,
      asMember: async (page) => {
        const member = await register()
        await signIn(page, member)
        return member
      },
      asAdmin: page => page.context().addCookies(admin.cookies),
    })
  },

  /** In every test: no console error, uncaught exception, CSP violation or hydration mismatch. */
  problems: [async ({ context }, use) => {
    const expected: RegExp[] = []
    const found: string[] = []
    const watch = (page: Page) => {
      page.on('console', (message) => {
        if (message.type() === 'error' || message.type() === 'warning') {
          found.push(`${page.url()} [${message.type()}] ${message.text()} (${message.location().url})`)
        }
      })
      page.on('pageerror', error => found.push(`${page.url()} [exception] ${error.message}`))
    }
    context.on('page', watch)
    await use({ expectConsole: pattern => expected.push(pattern) })
    expect(found.filter(text => !expected.some(pattern => pattern.test(text))), 'console errors').toEqual([])
  }, { auto: true }],
})

/** A page rendered by the server does not react to clicks until Vue has taken over. */
export async function ready(page: Page): Promise<void> {
  await page.waitForFunction(() => {
    const nuxt = (window as unknown as { useNuxtApp?: () => { isHydrating?: boolean } }).useNuxtApp
    return nuxt?.().isHydrating === false
  })
}

export async function open(page: Page, path: string): Promise<void> {
  await page.goto(path)
  await ready(page)
}

/** The whole page wears the given palette of a movie. */
export async function expectPalette(page: Page, theme: Theme, mode: 'light' | 'dark' = 'light'): Promise<void> {
  const rgb = (color: string) => `rgb(${[1, 3, 5].map(start => Number.parseInt(color.slice(start, start + 2), 16)).join(', ')})`
  await expect(page.locator('html')).toHaveCSS('background-color', rgb(theme[mode].bg))
  await expect(page.locator('html')).toHaveCSS('color', rgb(theme[mode].ink))
}

/** Opens "Language and appearance" and picks an option by its visible text. */
export async function choosePreference(page: Page, messages: typeof en, option: string): Promise<void> {
  await page.getByRole('button', { name: messages.preferences.title }).click()
  const dialog = page.getByRole('dialog')
  await dialog.getByText(option, { exact: true }).click()
  await page.keyboard.press('Escape')
  await expect(dialog).toBeHidden()
}

export const preferenceCookie = (baseURL: string, name: 'cineverse_locale' | 'cineverse_appearance', value: string) =>
  ({ name, value, url: baseURL })
