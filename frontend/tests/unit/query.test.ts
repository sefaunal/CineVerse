import { describe, expect, it } from 'vitest'
import { queryId, queryPage, queryText } from '../../app/utils/query'

describe('values from the address bar', () => {
  it('accepts only canonical ids', () => {
    expect(queryId('65a000000000000000000001')).toBe('65a000000000000000000001')
    for (const value of ['65A000000000000000000001', '65a00000000000000000001', '65a0000000000000000000012', 'ABC', '', '65a000000000000000000001\n', undefined, null, ['65a000000000000000000001']]) {
      expect(queryId(value)).toBe('')
    }
  })

  it('turns page numbers into indexes the backend accepts', () => {
    expect(queryPage('1')).toBe(0)
    expect(queryPage('7')).toBe(6)
    for (const value of ['0', '-3', '1.5', '1e9', 'x', '', ' 2', '99999999999', undefined, ['2', '3']]) {
      expect(queryPage(value)).toBe(0)
    }
  })

  it('trims and limits search text', () => {
    expect(queryText('  long road ')).toBe('long road')
    expect(queryText('x'.repeat(300))).toHaveLength(100)
    expect(queryText(['a', 'b'])).toBe('')
    expect(queryText(undefined)).toBe('')
  })
})
