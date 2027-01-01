/** Comment dates use one fixed time zone: server and browser have to render the same text. */
const TIME_ZONE = 'Europe/Istanbul'

export const formatRating = (rating: number, locale: string) =>
  new Intl.NumberFormat(locale, { minimumFractionDigits: 1, maximumFractionDigits: 1 }).format(rating)

/** For timestamps such as the date of a comment. */
export const formatDate = (instant: string, locale: string) =>
  new Intl.DateTimeFormat(locale, { dateStyle: 'long', timeZone: TIME_ZONE }).format(new Date(instant))

/** For days without a time, such as "2024-03-01". */
export const formatDay = (day: string, locale: string) =>
  new Intl.DateTimeFormat(locale, { dateStyle: 'long', timeZone: 'UTC' }).format(new Date(`${day}T00:00:00Z`))

export const formatCount = (count: number, locale: string) => new Intl.NumberFormat(locale).format(count)
export const yearOf = (day: string) => day.slice(0, 4)
export const names = (terms: { name: string }[]) => terms.map(term => term.name).join(', ')
export const initialOf = (name: string, locale: string) => (Array.from(name.trim())[0] ?? '?').toLocaleUpperCase(locale)

/**
 * Mirrors the rule of the backend: I, i, the dotless U+0131 and the dotted capital U+0130 count as the same letter.
 */
export const searchKey = (text: string) =>
  text.normalize('NFC').replace(/\s+/g, ' ').trim().replace(/[I\u0131\u0130]/g, 'i').toLowerCase()

/**
 * Makes huge titles fit their column: long titles get smaller type, and the longest word never runs past the line.
 * Used by .poster-title in main.css.
 */
export function titleFit(title: string): Record<string, string> {
  const length = title.length
  const scale = length <= 16 ? 1 : length <= 26 ? 0.82 : length <= 42 ? 0.62 : length <= 80 ? 0.44 : 0.3
  const longestWord = Math.max(4, ...title.split(/\s+/).map(word => word.length))
  return { '--title-scale': String(scale), '--title-word': String(Math.min(longestWord, 30)) }
}
