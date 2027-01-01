/** Adres çubuğundaki değerler elle yazılmış olabilir; biçimi bozuk olanlar yok sayılır. */
export const queryText = (value: unknown): string => (typeof value === 'string' ? value.trim().slice(0, 100) : '')

export const queryId = (value: unknown): string => (typeof value === 'string' && /^[0-9a-f]{24}$/.test(value) ? value : '')

/** Adreste 1'den, API'de 0'dan başlar. */
export const queryPage = (value: unknown): number =>
  (typeof value === 'string' && /^[1-9]\d{0,5}$/.test(value) ? Number(value) - 1 : 0)
