import type { Page } from '#shared/types/api'

const DEBOUNCE_MS = 250

/** Shared behaviour of the lists in the admin panel: search, paging, refresh after saving. */
export async function useAdminList<T>(key: string, load: (query: { q: string, page: number, size: number }) => Promise<Page<T>>) {
  const { locale } = useI18n()
  const messageOf = useErrorMessage()
  const q = ref('')
  const page = ref(0)
  const error = ref('')
  let data: Ref<Page<T>> | undefined
  let timer: ReturnType<typeof setTimeout> | undefined
  let latest = 0

  async function refresh() {
    const ticket = ++latest
    error.value = ''
    try {
      let result = await load({ q: q.value.trim(), page: page.value, size: 20 })
      // If the last record of the last page was deleted, go back one page.
      if (!result.items.length && page.value > 0) {
        page.value = Math.max(0, result.totalPages - 1)
        result = await load({ q: q.value.trim(), page: page.value, size: 20 })
      }
      if (ticket === latest && data) {
        data.value = result
      }
    }
    catch (cause) {
      if (ticket === latest) {
        error.value = messageOf(cause)
      }
    }
  }

  watch(q, () => {
    clearTimeout(timer)
    timer = setTimeout(() => {
      page.value = 0
      void refresh()
    }, DEBOUNCE_MS)
  })
  watch(locale, () => error.value && refresh())
  onScopeDispose(() => clearTimeout(timer))

  const goTo = (target: number) => {
    page.value = target
    return refresh()
  }

  // Awaited last: watchers created after an await are not bound to the component and would outlive it.
  const loaded = await usePageData(key, () => load({ q: '', page: 0, size: 20 }))
  data = loaded.data
  return { q, page, error, data: loaded.data, refresh, goTo }
}
