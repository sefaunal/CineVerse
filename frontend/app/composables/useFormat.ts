import * as format from '~/utils/format'

/** Numbers and dates in the language of the page. */
export function useFormat() {
  const { locale } = useI18n()
  return {
    formatRating: (rating: number) => format.formatRating(rating, locale.value),
    formatDate: (instant: string) => format.formatDate(instant, locale.value),
    formatDay: (day: string) => format.formatDay(day, locale.value),
    formatCount: (count: number) => format.formatCount(count, locale.value),
    initialOf: (name: string) => format.initialOf(name, locale.value),
  }
}
