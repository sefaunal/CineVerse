import { describe, expect, it } from 'vitest'
import en from '../../i18n/locales/en.json'
import tr from '../../i18n/locales/tr.json'

type Messages = { [key: string]: string | Messages }

function flatten(messages: Messages, prefix = ''): Map<string, string> {
  return new Map(Object.entries(messages).flatMap(([key, value]) =>
    typeof value === 'string' ? [[prefix + key, value] as const] : [...flatten(value, `${prefix}${key}.`)]))
}

const english = flatten(en)
const turkish = flatten(tr)
const placeholders = (text: string) => [...new Set(text.match(/\{\w+\}/g))].sort()

describe('locale files', () => {
  it('have the same keys', () => {
    expect(english.size).toBeGreaterThan(100)
    expect([...turkish.keys()].sort()).toEqual([...english.keys()].sort())
  })

  it('use the same placeholders', () => {
    for (const [key, text] of english) {
      expect(placeholders(turkish.get(key) ?? ''), key).toEqual(placeholders(text))
    }
  })

  it('leave nothing empty', () => {
    for (const [key, text] of [...english, ...turkish]) {
      expect(text.split('|').every(form => form.trim()), key).toBe(true)
    }
  })

  it('are really translated', () => {
    // Identical texts are fine only for names and patterns without words.
    const same = [...english].filter(([key, text]) => turkish.get(key) === text && /[a-z]/i.test(text.replace(/\{\w+\}/g, '')))
    expect(same.map(([key]) => key)).toEqual(['preferences.tr', 'preferences.en', 'home.imdb', 'admin.menu', 'adminMovies.imdb'])
  })
})
