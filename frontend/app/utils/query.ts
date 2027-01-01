/** Values in the address bar may be typed by hand; malformed ones are ignored. */
export const queryText = (value: unknown): string => (typeof value === 'string' ? value.trim().slice(0, 100) : '')

export const queryId = (value: unknown): string => (typeof value === 'string' && /^[0-9a-f]{24}$/.test(value) ? value : '')

/** Pages start at 1 in the address and at 0 in the API. */
export const queryPage = (value: unknown): number =>
  (typeof value === 'string' && /^[1-9]\d{0,5}$/.test(value) ? Number(value) - 1 : 0)
