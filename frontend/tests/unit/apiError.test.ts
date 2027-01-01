import { describe, expect, it } from 'vitest'
import { ApiError, messageOf } from '../../app/utils/apiError'

describe('ApiError.of', () => {
  it('takes message and field errors from the problem body', () => {
    const error = ApiError.of(400, { title: 'x', status: 400, detail: 'Gönderilen bilgiler geçersiz.', errors: { email: 'Geçersiz' } })
    expect(error).toBeInstanceOf(Error)
    expect(error.statusCode).toBe(400)
    expect(error.message).toBe('Gönderilen bilgiler geçersiz.')
    expect(error.errors).toEqual({ email: 'Geçersiz' })
  })

  it.each([undefined, null, '', '<html>502</html>', 7, {}])('survives the unexpected body %j', (body) => {
    const error = ApiError.of(502, body)
    expect(error.statusCode).toBe(502)
    expect(error.message).toBe('Beklenmeyen bir hata oluştu.')
    expect(error.errors).toEqual({})
  })
})

describe('messageOf', () => {
  it('shows server messages', () => {
    expect(messageOf(new ApiError(409, 'Bu adda bir film zaten var.'))).toBe('Bu adda bir film zaten var.')
  })

  it.each([new TypeError('x is undefined'), 'text', undefined])('hides internal failures', (error) => {
    expect(messageOf(error)).toBe('Beklenmeyen bir hata oluştu. Tekrar deneyin.')
  })
})
