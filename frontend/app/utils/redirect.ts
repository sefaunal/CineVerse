/** Where to return after login. Only paths inside the site: "//other.site" and "/\other.site" would lead away. */
export function safeRedirect(target: unknown, fallback = '/'): string {
  return typeof target === 'string' && /^\/(?![/\\])[^\\\s]*$/.test(target) ? target : fallback
}
