import type { Cookie, Page } from '@playwright/test'
import { test as base, expect } from '@playwright/test'
import { Api, Catalog, unique } from './api'

export { expect } from '@playwright/test'
export { file, unique } from './api'
export * from './png'

export const PASSWORD = 'Deneme-Parola-1'
const adminUsername = process.env.E2E_ADMIN_USERNAME ?? ''
const adminPassword = process.env.E2E_ADMIN_PASSWORD ?? ''

export interface Member {
  username: string
  email: string
  firstName: string
}

interface Problems {
  /** Testin bilerek yol açtığı konsol hatası, ör. yanlış parolada 401. */
  expectConsole: (pattern: RegExp) => void
}

interface Accounts {
  register: () => Promise<Member>
  /** Sayfayı bu üye olarak açar; giriş formu ayrıca sınanır. */
  signIn: (page: Page, member: Member) => Promise<void>
  /** Yeni bir üye oluşturur ve sayfayı onun oturumuyla açar. */
  asMember: (page: Page) => Promise<Member>
  asAdmin: (page: Page) => Promise<void>
}

export const test = base.extend<
  { problems: Problems, catalog: Catalog, accounts: Accounts },
  { admin: { api: Api, cookies: Cookie[] } }
>({
  // Yönetici koşu boyunca bir kez giriş yapar.
  admin: [async ({ playwright }, use, { project }) => {
    const context = await playwright.request.newContext({ baseURL: project.use.baseURL })
    const api = new Api(context)
    expect(adminUsername && adminPassword, 'E2E_ADMIN_USERNAME ve E2E_ADMIN_PASSWORD tanımlı olmalı').toBeTruthy()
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
      const username = `uye-${unique()}`
      const member = { username, email: `${username}@example.com`, firstName: 'Ayşe' }
      // Kayıt sayısı adres başına sınırlı; NUXT_TRUST_PROXY açık kurulumda her üye ayrı bir adresten gelir.
      const address = `198.18.${Math.floor(Math.random() * 256)}.${Math.floor(Math.random() * 254) + 1}`
      const context = await playwright.request.newContext({ baseURL, extraHTTPHeaders: { 'X-Forwarded-For': address } })
      const response = await new Api(context).send('POST', '/auth/register', { data: { ...member, lastName: 'Yılmaz', password: PASSWORD } })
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

  /** Her testte: konsol hatası, yakalanmamış istisna, CSP ihlali ya da sunucu-tarayıcı uyuşmazlığı olmamalı. */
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
    expect(found.filter(text => !expected.some(pattern => pattern.test(text))), 'konsol hataları').toEqual([])
  }, { auto: true }],
})

/** Sunucudan gelen sayfa, Vue bağlanana kadar tıklamalara yanıt vermez. */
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

/** Sayfanın o anki zemin rengi, #rrggbb. */
export async function expectBackground(page: Page, color: string): Promise<void> {
  await expect(page.locator('html')).toHaveAttribute('style', new RegExp(`--bg: ?${color}(;|$)`))
  const [r, g, b] = [1, 3, 5].map(start => Number.parseInt(color.slice(start, start + 2), 16))
  await expect(page.locator('html')).toHaveCSS('background-color', `rgb(${r}, ${g}, ${b})`)
  await expect(page.locator('meta[name="theme-color"]')).toHaveAttribute('content', color)
}
