import { describe, expect, it } from 'vitest'
import { safeRedirect } from '../../app/utils/redirect'

describe('safeRedirect', () => {
  it.each(['/', '/account', '/movies?sort=rating&genre=1', '/movies/abc#comments', '/a//b'])('keeps the local path %j', (path) => {
    expect(safeRedirect(path)).toBe(path)
  })

  it.each([
    '//evil.example', '///evil.example', '/\\evil.example', '\\\\evil.example', '/a\\b',
    'https://evil.example', 'javascript:alert(1)', 'evil.example', '', ' /account', '/\t/evil.example', '/\n/evil.example', '/account\n',
  ])('refuses %j', (target) => {
    expect(safeRedirect(target)).toBe('/')
  })

  it.each([undefined, null, 42, ['/account', '//evil.example'], { path: '/account' }])('refuses the non-string %j', (target) => {
    expect(safeRedirect(target)).toBe('/')
  })

  it('never resolves to another origin', () => {
    for (const first of ['/', '\\', '\t', '\n', '\r', ' ', '%2f', '.', '@', ':']) {
      for (const second of ['/', '\\', '\t', '.', '@']) {
        const target = safeRedirect(`/${first}${second}evil.example`)
        expect(new URL(target, 'https://site.example').origin).toBe('https://site.example')
      }
    }
  })

  it('uses the given fallback', () => {
    expect(safeRedirect('//evil.example', '/movies')).toBe('/movies')
  })
})
