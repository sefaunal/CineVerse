import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { clearDrafts, readDraft, saveDraft } from '../../app/utils/commentDraft'

/** sessionStorage gibi: kayıtlar nesnenin kendi anahtarlarıdır. */
class FakeStorage {
  [key: string]: unknown
  getItem(key: string) { return Object.hasOwn(this, key) ? this[key] as string : null }
  setItem(key: string, value: string) { this[key] = value }
  removeItem(key: string) { Reflect.deleteProperty(this, key) }
}

beforeEach(() => vi.stubGlobal('sessionStorage', new FakeStorage()))
afterEach(() => vi.unstubAllGlobals())

describe('comment drafts', () => {
  it('are kept per movie', () => {
    saveDraft('a', 'bir')
    saveDraft('b', 'iki')
    expect(readDraft('a')).toBe('bir')
    expect(readDraft('b')).toBe('iki')
    expect(readDraft('c')).toBe('')
  })

  it('disappear when the text is emptied', () => {
    saveDraft('a', 'bir')
    saveDraft('a', '')
    expect(readDraft('a')).toBe('')
  })

  it('are cleared without touching other data', () => {
    saveDraft('a', 'bir')
    saveDraft('b', 'iki')
    sessionStorage.setItem('other', 'x')
    clearDrafts()
    expect([readDraft('a'), readDraft('b'), sessionStorage.getItem('other')]).toEqual(['', '', 'x'])
  })

  it('never fail when storage is unavailable', () => {
    vi.stubGlobal('sessionStorage', undefined)
    expect(() => saveDraft('a', 'bir')).not.toThrow()
    expect(() => clearDrafts()).not.toThrow()
    expect(readDraft('a')).toBe('')
  })
})
