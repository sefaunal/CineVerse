import { describe, expect, it } from 'vitest'
import { contrast, NEUTRAL, safeTheme, STAGE, themeVars } from '../../app/utils/theme'

const light = { bg: '#f4c9a0', ink: '#2b1405', accent: '#8a1c1c', accentInk: '#ffffff' }
const dark = { bg: '#2b1405', ink: '#ffe9d6', accent: '#ffb07a', accentInk: '#2b1405' }
const theme = { light, dark }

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
    const upper = { light: { ...light, bg: '#ABCDEF' }, dark }
    expect(safeTheme(upper)).toBe(upper)
  })

  it.each([
    'red', '#fff', '#12345g', '#1234567', '', ' #102030', '#102030;background:url(//evil.example)', '#102030\n',
  ])('replaces the whole theme when one value is %j', (value) => {
    for (const key of ['bg', 'ink', 'accent', 'accentInk']) {
      expect(safeTheme({ light: { ...light, [key]: value }, dark })).toBe(STAGE)
      expect(safeTheme({ light, dark: { ...dark, [key]: value } })).toBe(STAGE)
    }
  })

  it('uses the fallback when there is no theme or half of one', () => {
    expect(safeTheme(null, NEUTRAL)).toBe(NEUTRAL)
    expect(safeTheme(undefined)).toBe(STAGE)
    expect(safeTheme({ light } as never)).toBe(STAGE)
    expect(safeTheme(light as never)).toBe(STAGE)
  })
})

describe('neutral palettes', () => {
  it.each([['NEUTRAL', NEUTRAL], ['STAGE', STAGE]] as const)('%s is readable in light and dark', (_, palettes) => {
    for (const { bg, ink, accent, accentInk } of [palettes.light, palettes.dark]) {
      expect(contrast(ink, bg)).toBeGreaterThanOrEqual(4.5)
      expect(contrast(accentInk, accent)).toBeGreaterThanOrEqual(4.5)
      expect(contrast(accent, bg)).toBeGreaterThanOrEqual(3)
    }
  })
})

describe('themeVars', () => {
  it('carries both palettes, so that CSS alone can choose', () => {
    expect(themeVars(theme)).toMatchObject({
      '--light-bg': light.bg, '--light-ink': light.ink, '--light-accent': light.accent, '--light-accent-ink': light.accentInk,
      '--dark-bg': dark.bg, '--dark-ink': dark.ink, '--dark-accent': dark.accent, '--dark-accent-ink': dark.accentInk,
    })
  })

  it.each([
    theme, NEUTRAL, STAGE,
    // An accent close to the text color, which vanishes on the inverted section.
    { light: { ...light, accent: '#3a1a08' }, dark: { ...dark, accent: '#ffe0c0' } },
    { light: { bg: '#bcbcbc', ink: '#000000', accent: '#4a4a4a', accentInk: '#ffffff' }, dark: { bg: '#000000', ink: '#8a8a8a', accent: '#767676', accentInk: '#000000' } },
  ])('keeps the contrasting section readable: %j', (input) => {
    const vars = themeVars(input)
    for (const mode of ['light', 'dark']) {
      const color = (name: string) => vars[`--${mode}-${name}`]!
      expect(contrast(color('inverse-ink'), color('inverse'))).toBeGreaterThanOrEqual(4.5)
      expect(contrast(color('inverse-accent'), color('inverse'))).toBeGreaterThanOrEqual(3)
      expect(contrast(color('inverse-accent-ink'), color('inverse-accent'))).toBeGreaterThanOrEqual(4.5)
    }
  })

  it('contains nothing but plain colors', () => {
    expect(Object.values(themeVars(theme)).filter(value => !/^#[0-9a-f]{6}$/.test(value))).toEqual([])
  })
})
