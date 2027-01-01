import { ApiError } from '~/utils/apiError'

/** Sayfanın vazgeçilmez verisi: gelmezse sayfa yerine hata sayfası gösterilir. */
export async function usePageData<T>(key: string, load: () => Promise<T>) {
  const { data, error, refresh } = await useAsyncData(key, async () => {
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
  return { data: data as Ref<T>, refresh }
}
