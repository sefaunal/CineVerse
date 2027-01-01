import type { UserMe } from '#shared/types/api'

/** The logged-in user; filled in on the server and sent to the browser with the page. */
export const useMe = () => useState<UserMe | null>('me', () => null)
