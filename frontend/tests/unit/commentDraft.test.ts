import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { clearDrafts, readDraft, saveDraft } from '../../app/utils/commentDraft'

/** Like sessionStorage: the entries are own keys of the object. */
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
    saveDraft('a', 'first')
    saveDraft('b', 'second')
    expect(readDraft('a')).toBe('first')
    expect(readDraft('b')).toBe('second')
    expect(readDraft('c')).toBe('')
  })

  it('disappear when the text is emptied', () => {
    saveDraft('a', 'first')
    saveDraft('a', '')
    expect(readDraft('a')).toBe('')
  })

  it('are cleared without touching other data', () => {
    saveDraft('a', 'first')
    saveDraft('b', 'second')
    sessionStorage.setItem('other', 'x')
    clearDrafts()
    expect([readDraft('a'), readDraft('b'), sessionStorage.getItem('other')]).toEqual(['', '', 'x'])
  })

  it('never fail when storage is unavailable', () => {
    vi.stubGlobal('sessionStorage', undefined)
    expect(() => saveDraft('a', 'first')).not.toThrow()
    expect(() => clearDrafts()).not.toThrow()
    expect(readDraft('a')).toBe('')
  })
})
