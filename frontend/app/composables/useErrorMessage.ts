import { ApiError } from '~/utils/apiError'

export function useErrorMessage() {
  const { t } = useI18n()
  return (error: unknown) => (error instanceof ApiError ? error.message : t('errors.unexpected'))
}
