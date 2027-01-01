import { describe, expect, it } from 'vitest'
import { contrast, NEUTRAL, NIGHT, safeTheme, themeVars } from '../../app/utils/theme'

const theme = { bg: '#102030', ink: '#ffffff', accent: '#ffcc00', accentInk: '#000000' }

describe('contrast', () => {
  it('matches the WCAG reference values', () => {
    expect(contrast('#000000', '#ffffff')).toBeCloseTo(21, 5)
    expect(contrast('#777777', '#ffffff')).toBeCloseTo(4.48, 2)
    expect(contrast('#123456', '#123456')).toBe(1)
  })

  it('does not depend on the order of the colors', () => {
    expect(contrast('#c01a27', '#ffeadb')).toBe(contrast('#ffeadb', '#c01a27'))
  })
})

describe('safeTheme', () => {
  it('keeps a valid theme, in either case', () => {
    expect(safeTheme(theme)).toBe(theme)
    const upper = { ...theme, bg: '#ABCDEF' }
    expect(safeTheme(upper)).toBe(upper)
  })

  it.each([
    'red', '#fff', '#12345g', '#1234567', '', ' #102030', '#102030;background:url(//evil.example)', '#102030\n',
  ])('replaces the whole theme when one value is %j', (value) => {
    for (const key of ['bg', 'ink', 'accent', 'accentInk']) {
      expect(safeTheme({ ...theme, [key]: value })).toBe(NIGHT)
    }
  })

  it('uses the given fallback when there is no theme', () => {
    expect(safeTheme(null, NEUTRAL)).toBe(NEUTRAL)
    expect(safeTheme(undefined)).toBe(NIGHT)
  })
})

describe('themeVars', () => {
  it('passes a well separated theme through', () => {
    expect(themeVars(theme)).toMatchObject({
      '--bg': '#102030', '--ink': '#ffffff', '--accent': '#ffcc00', '--accent-ink': '#000000',
    })
  })

  it('replaces an accent that disappears on the background', () => {
    const vars = themeVars({ bg: '#102030', ink: '#ffffff', accent: '#152535', accentInk: '#ffffff' })
    expect(vars).toMatchObject({ '--accent': '#ffffff', '--accent-ink': '#102030' })
  })

  it('replaces an accent that disappears on the inverted section', () => {
    const vars = themeVars(theme)
    // Yellow on the white ink color is unreadable.
    expect(vars).toMatchObject({ '--accent-inverse': '#102030', '--accent-inverse-ink': '#ffffff' })
  })

  it.each([
    theme, NEUTRAL, NIGHT,
    { bg: '#808080', ink: '#000000', accent: '#858585', accentInk: '#000000' },
    { bg: '#ffffff', ink: '#595959', accent: '#767676', accentInk: '#ffffff' },
  ])('always yields readable buttons that stand out: %j', (input) => {
    const vars = themeVars(input) as Record<'--bg' | '--ink' | '--accent' | '--accent-ink' | '--accent-inverse' | '--accent-inverse-ink', string>
    expect(contrast(vars['--accent'], vars['--bg'])).toBeGreaterThanOrEqual(3)
    expect(contrast(vars['--accent-ink'], vars['--accent'])).toBeGreaterThanOrEqual(4.5)
    expect(contrast(vars['--accent-inverse'], vars['--ink'])).toBeGreaterThanOrEqual(3)
    expect(contrast(vars['--accent-inverse-ink'], vars['--accent-inverse'])).toBeGreaterThanOrEqual(4.5)
  })
})
