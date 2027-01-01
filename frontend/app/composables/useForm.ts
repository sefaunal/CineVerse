import { ApiError } from '~/utils/apiError'

/**
 * State and field errors of a submission. An error without a field is shown as `message`.
 *
 * Submit buttons are disabled through `blocked`: a form sent before the page is interactive would be submitted by the
 * browser itself. Forms with passwords also carry method="post", so that a password can never end up in the address.
 */
export function useForm() {
  const { locale } = useI18n()
  const messageOf = useErrorMessage()
  const pending = ref(false)
  const hydrated = ref(false)
  onMounted(() => { hydrated.value = true })
  const blocked = computed(() => pending.value || !hydrated.value)
  const message = ref('')
  const errors = ref<Record<string, string>>({})
  // The texts came from the backend in the old language.
  watch(locale, () => {
    message.value = ''
    errors.value = {}
  })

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
      // The invalid field may be off screen.
      void nextTick(() => document.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus())
      return undefined
    }
    finally {
      pending.value = false
    }
  }

  return { pending, blocked, message, errors, submit }
}
