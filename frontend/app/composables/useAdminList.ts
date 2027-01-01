import type { Page } from '#shared/types/api'
import { messageOf } from '~/utils/apiError'

const DEBOUNCE_MS = 250

/** Panel listelerinin ortak davranışı: arama, sayfalama, kayıttan sonra yenileme. */
export async function useAdminList<T>(key: string, load: (query: { q: string, page: number, size: number }) => Promise<Page<T>>) {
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
      // Son sayfadaki son kayıt silindiyse bir önceki sayfaya dönülür.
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
  onScopeDispose(() => clearTimeout(timer))

  const goTo = (target: number) => {
    page.value = target
    return refresh()
  }

  // En sonda beklenir: await'ten sonra kurulan izleyiciler bileşene bağlanmaz ve sayfa kapanınca durmaz.
  const loaded = await usePageData(key, () => load({ q: '', page: 0, size: 20 }))
  data = loaded.data
  return { q, page, error, data: loaded.data, refresh, goTo }
}
