import { describe, expect, it } from 'vitest'
import { formatCount, formatDate, formatDay, formatRating, initialOf, names, searchKey, titleFit, yearOf } from '../../app/utils/format'

describe('numbers and dates', () => {
  it('follow the language', () => {
    expect([formatRating(8, 'en'), formatRating(8, 'tr')]).toEqual(['8.0', '8,0'])
    expect([formatCount(1234567, 'en'), formatCount(1234567, 'tr')]).toEqual(['1,234,567', '1.234.567'])
    expect([formatDay('2024-03-01', 'en'), formatDay('2024-03-01', 'tr')]).toEqual(['March 1, 2024', '1 Mart 2024'])
    expect(formatDate('2024-02-29T12:00:00Z', 'tr')).toBe('29 Şubat 2024')
  })

  it('show calendar days as they are, in every time zone', () => {
    expect(formatDay('1999-12-31', 'en')).toBe('December 31, 1999')
    expect(yearOf('1999-12-31')).toBe('1999')
  })

  it('show instants in one fixed time zone', () => {
    expect(formatDate('2024-02-29T20:59:59Z', 'en')).toBe('February 29, 2024')
    expect(formatDate('2024-02-29T21:00:00Z', 'en')).toBe('March 1, 2024')
  })
})

describe('text', () => {
  it('joins names', () => {
    expect(names([])).toBe('')
    expect(names([{ name: 'Drama' }, { name: 'Comedy' }])).toBe('Drama, Comedy')
  })

  it('takes the initial of the language and keeps surrogate pairs whole', () => {
    expect([initialOf('ipek', 'tr'), initialOf('ipek', 'en')]).toEqual(['İ', 'I'])
    expect(initialOf('ışık', 'tr')).toBe('I')
    expect(initialOf('  şule', 'tr')).toBe('Ş')
    expect(initialOf('😀 x', 'en')).toBe('😀')
    expect(initialOf('   ', 'en')).toBe('?')
  })

  it('treats all four Turkish i letters alike when searching', () => {
    const keys = ['ISPARTA', 'ısparta', 'İsparta', 'isparta'].map(searchKey)
    expect(new Set(keys)).toEqual(new Set(['isparta']))
    expect(searchKey('  ÇIĞLIK \n  2 ')).toBe('çiğlik 2')
    // "ş" as one character and as s + cedilla.
    expect(searchKey('s\u0327ule')).toBe(searchKey('şule'))
  })
})

describe('titleFit', () => {
  const scale = (title: string) => Number(titleFit(title)['--title-scale'])

  it('never grows with a longer title', () => {
    const scales = Array.from({ length: 200 }, (_, i) => scale('x'.repeat(i + 1)))
    expect(scales).toEqual([...scales].sort((a, b) => b - a))
    expect(scales[0]).toBe(1)
    expect(scales.at(-1)).toBeGreaterThan(0)
  })

  it('reports the longest word within bounds', () => {
    expect(titleFit('Up')['--title-word']).toBe('4')
    expect(titleFit('The Extraordinary Day')['--title-word']).toBe('13')
    expect(titleFit('x'.repeat(200))['--title-word']).toBe('30')
  })
})
