import { ApiError, messageOf } from '~/utils/apiError'

/**
 * Gönderim durumu ve alan hataları. Alana bağlanamayan hata `message` olarak gösterilir.
 *
 * Gönder düğmeleri `blocked` ile kapatılır: sayfa etkileşime hazır olmadan tıklanan form tarayıcının kendi
 * yöntemiyle gönderilirdi. Parola alanı olan formlar ayrıca method="post" taşır ki parola adrese hiç yazılmasın.
 */
export function useForm() {
  const pending = ref(false)
  const hydrated = ref(false)
  onMounted(() => { hydrated.value = true })
  const blocked = computed(() => pending.value || !hydrated.value)
  const message = ref('')
  const errors = ref<Record<string, string>>({})

  async function submit<T>(action: () => Promise<T>): Promise<T | undefined> {
    if (pending.value) {
      return undefined
    }
    pending.value = true
    message.value = ''
    errors.value = {}
    try {
      return await action()
    }
    catch (error) {
      errors.value = error instanceof ApiError ? error.errors : {}
      message.value = messageOf(error)
      // Hatalı alan ekranın dışında kalmış olabilir.
      void nextTick(() => document.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus())
      return undefined
    }
    finally {
      pending.value = false
    }
  }

  return { pending, blocked, message, errors, submit }
}
