/** The reduced-motion rule in the CSS does not cover scrolling done by scripts. */
export const scrollBehavior = (): ScrollBehavior =>
  window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth'
