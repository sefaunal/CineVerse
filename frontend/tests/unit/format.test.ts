import { describe, expect, it } from 'vitest'
import { formatCount, formatDate, formatDay, formatRating, initialOf, names, searchKey, titleFit, yearOf } from '../../app/utils/format'

describe('numbers and dates', () => {
  it('formats the Turkish way', () => {
    expect(formatRating(8)).toBe('8,0')
    expect(formatRating(8.25)).toMatch(/^8,[23]$/)
    expect(formatRating(10)).toBe('10,0')
    expect(formatCount(1234567)).toBe('1.234.567')
  })

  it('shows calendar days as they are, in every time zone', () => {
    expect(formatDay('2024-03-01')).toBe('1 Mart 2024')
    expect(formatDay('1999-12-31')).toBe('31 Aralık 1999')
    expect(yearOf('1999-12-31')).toBe('1999')
  })

  it('shows instants in Istanbul time', () => {
    expect(formatDate('2024-02-29T20:59:59Z')).toBe('29 Şubat 2024')
    expect(formatDate('2024-02-29T21:00:00Z')).toBe('1 Mart 2024')
  })
})

describe('text', () => {
  it('joins names', () => {
    expect(names([])).toBe('')
    expect(names([{ name: 'Dram' }, { name: 'Komedi' }])).toBe('Dram, Komedi')
  })

  it('takes a Turkish initial and keeps surrogate pairs whole', () => {
    expect(initialOf('ipek')).toBe('İ')
    expect(initialOf('ışık')).toBe('I')
    expect(initialOf('  şule')).toBe('Ş')
    expect(initialOf('😀 x')).toBe('😀')
    expect(initialOf('   ')).toBe('?')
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
