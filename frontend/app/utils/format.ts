const ratingFormat = new Intl.NumberFormat('tr', { minimumFractionDigits: 1, maximumFractionDigits: 1 })
// Saat dilimi sabit: sunucu ile tarayıcı aynı metni üretmezse sayfa yeniden çizilir.
const dateFormat = new Intl.DateTimeFormat('tr', { dateStyle: 'long', timeZone: 'Europe/Istanbul' })
const dayFormat = new Intl.DateTimeFormat('tr', { dateStyle: 'long', timeZone: 'UTC' })
const countFormat = new Intl.NumberFormat('tr')

export const formatRating = (rating: number) => ratingFormat.format(rating)
/** Zaman damgası, ör. yorum tarihi. */
export const formatDate = (instant: string) => dateFormat.format(new Date(instant))
/** Saatsiz gün, ör. "2024-03-01". */
export const formatDay = (day: string) => dayFormat.format(new Date(`${day}T00:00:00Z`))
export const formatCount = (count: number) => countFormat.format(count)
export const yearOf = (day: string) => day.slice(0, 4)
export const names = (terms: { name: string }[]) => terms.map(term => term.name).join(', ')
export const initialOf = (name: string) => (Array.from(name.trim())[0] ?? '?').toLocaleUpperCase('tr')

/** Aramada I, ı, İ ve i aynı harf sayılır; backend'in kuralıyla aynı. */
export const searchKey = (text: string) =>
  text.normalize('NFC').replace(/\s+/g, ' ').trim().replace(/[Iıİ]/g, 'i').toLowerCase()

/**
 * Dev başlıklar sütuna sığsın: uzun adda punto küçülür, en uzun kelime de satırı taşırmaz.
 * Değerler main.css içindeki .poster-title kuralında kullanılır.
 */
export function titleFit(title: string): Record<string, string> {
  const length = title.length
  const scale = length <= 16 ? 1 : length <= 26 ? 0.82 : length <= 42 ? 0.62 : length <= 80 ? 0.44 : 0.3
  const longestWord = Math.max(4, ...title.split(/\s+/).map(word => word.length))
  return { '--title-scale': String(scale), '--title-word': String(Math.min(longestWord, 30)) }
}
