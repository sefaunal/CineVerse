/** CSS'teki azaltılmış hareket kuralı betikle yapılan kaydırmayı kapsamaz. */
export const scrollBehavior = (): ScrollBehavior =>
  window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth'
