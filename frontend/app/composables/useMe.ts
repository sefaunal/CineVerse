import type { UserMe } from '#shared/types/api'

/** Oturumdaki kullanıcı; sunucuda doldurulur, tarayıcıya sayfayla birlikte gelir. */
export const useMe = () => useState<UserMe | null>('me', () => null)
