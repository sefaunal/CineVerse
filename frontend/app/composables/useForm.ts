import { ApiError, messageOf } from '~/utils/apiError'

/** Gönderim durumu ve alan hataları. Alana bağlanamayan hata `message` olarak gösterilir. */
export function useForm() {
  const pending = ref(false)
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

  return { pending, message, errors, submit }
}
