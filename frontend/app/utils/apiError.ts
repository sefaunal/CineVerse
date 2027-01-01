/** An answer the backend sent on purpose; its message is already in the language of the page. */
export class ApiError extends Error {
  readonly statusCode: number
  /** Messages by form field */
  readonly errors: Record<string, string>

  constructor(statusCode: number, message: string, errors: Record<string, string> = {}) {
    super(message)
    this.name = 'ApiError'
    this.statusCode = statusCode
    this.errors = errors
  }
}
