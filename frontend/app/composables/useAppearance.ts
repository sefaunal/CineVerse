export type Appearance = 'light' | 'dark'

/** The chosen appearance, or null to follow the device. */
export function useAppearance() {
  const cookie = useCookie<string | null>('cineverse_appearance', { path: '/', sameSite: 'lax', maxAge: 60 * 60 * 24 * 365 })
  return computed<Appearance | null>({
    get: () => (cookie.value === 'light' || cookie.value === 'dark' ? cookie.value : null),
    set: (value) => { cookie.value = value },
  })
}
