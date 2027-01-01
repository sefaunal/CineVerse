/** Girişten sonra dönülecek adres. Yalnızca site içi yollar; "//baska.site" ve "/\baska.site" dışarı çıkarırdı. */
export function safeRedirect(target: unknown, fallback = '/'): string {
  return typeof target === 'string' && /^\/(?![/\\])[^\\\s]*$/.test(target) ? target : fallback
}
