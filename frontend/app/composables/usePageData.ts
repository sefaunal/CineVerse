import { ApiError, messageOf } from '~/utils/apiError'

/**
 * Sayfanın vazgeçilmez verisi. İlk yükleme başarısızsa hata sayfası gösterilir; sonraki yenileme başarısızsa eldeki
 * veri kalır ve neden `failure` içinde durur.
 */
export async function usePageData<T>(key: string, load: () => Promise<T>) {
  const { data, error } = await useAsyncData(key, async () => {
    try {
      return await load()
    }
    catch (cause) {
      // Nuxt, kendi hata türünde olmayan istisnaları sunucuda 500'e çevirip gizler; 404 ise 404 kalmalı.
      throw cause instanceof ApiError ? createError({ statusCode: cause.statusCode, message: cause.message }) : cause
    }
  }, { deep: true })
  if (error.value || data.value == null) {
    throw createError({
      statusCode: error.value?.statusCode ?? 500,
      message: error.value?.message,
      fatal: true,
    })
  }

  const current = data as Ref<T>
  const failure = ref('')
  let latest = 0
  async function refresh() {
    const ticket = ++latest
    try {
      const fresh = await load()
      if (ticket === latest) {
        current.value = fresh
        failure.value = ''
      }
    }
    catch (cause) {
      if (ticket === latest) {
        failure.value = messageOf(cause)
      }
    }
  }
  return { data: current, refresh, failure }
}
