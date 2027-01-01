import { ApiError } from '~/utils/apiError'

/**
 * Data a page cannot do without. If the first load fails, the error page is shown; if a later refresh fails, the data
 * at hand stays and `failure` holds the reason.
 */
export async function usePageData<T>(key: string, load: () => Promise<T>) {
  const { locale } = useI18n()
  const messageOf = useErrorMessage()
  const failure = ref('')
  let current: Ref<T> | undefined
  let latest = 0
  async function refresh() {
    const ticket = ++latest
    try {
      const fresh = await load()
      if (ticket === latest && current) {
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
  // Trying again either fixes the failure or explains it in the new language.
  watch(locale, () => failure.value && refresh())

  // Awaited last: watchers created after an await are not bound to the component and would outlive it.
  const { data, error } = await useAsyncData(key, async () => {
    try {
      return await load()
    }
    catch (cause) {
      // On the server Nuxt hides errors that are not its own type behind a 500; a 404 has to stay a 404.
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

  current = data as Ref<T>
  return { data: current, refresh, failure }
}
