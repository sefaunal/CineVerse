import type { Palette, Theme } from '#shared/types/api'

/** Pages that do not belong to a movie. */
export const NEUTRAL: Theme = {
  light: { bg: '#ffffff', ink: '#1c0a12', accent: '#c01a27', accentInk: '#ffffff' },
  dark: { bg: '#1c0a12', ink: '#ffeadb', accent: '#ff7a66', accentInk: '#2a0a0c' },
}
/** Full-screen pages without a movie: the empty catalogue, actors, errors. */
export const STAGE: Theme = {
  light: { bg: '#ffeadb', ink: '#1c0a12', accent: '#c01a27', accentInk: '#ffffff' },
  dark: { bg: '#1c0a12', ink: '#ffeadb', accent: '#ff7a66', accentInk: '#2a0a0c' },
}

const HEX = /^#[0-9a-f]{6}$/i

const channels = (hex: string) =>
  [1, 3, 5].map(start => Number.parseInt(hex.slice(start, start + 2), 16)) as [number, number, number]

function luminance(hex: string): number {
  const [r, g, b] = channels(hex).map((channel) => {
    const value = channel / 255
    return value <= 0.04045 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4
  }) as [number, number, number]
  return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

export function contrast(first: string, second: string): number {
  const a = luminance(first)
  const b = luminance(second)
  return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05)
}

const isPalette = (palette: Palette | undefined) =>
  !!palette && [palette.bg, palette.ink, palette.accent, palette.accentInk].every(color => HEX.test(color))

/** The colours end up in a style attribute, so a single value that is not #rrggbb rejects the whole theme. */
export function safeTheme(theme: Theme | null | undefined, fallback: Theme = STAGE): Theme {
  return theme && isPalette(theme.light) && isPalette(theme.dark) ? theme : fallback
}

const darken = (hex: string) =>
  `#${channels(hex).map(channel => Math.round(channel * 0.55).toString(16).padStart(2, '0')).join('')}`

/**
 * Colours of the contrasting section: by day the page turned inside out, by night a deeper tone of the page, because
 * a large light area would glare.
 */
function inverse({ bg, ink, accent, accentInk }: Palette, dark: boolean) {
  const surface = dark ? darken(bg) : ink
  const text = dark ? ink : bg
  return contrast(accent, surface) >= 3
    ? { 'inverse': surface, 'inverse-ink': text, 'inverse-accent': accent, 'inverse-accent-ink': accentInk }
    : { 'inverse': surface, 'inverse-ink': text, 'inverse-accent': text, 'inverse-accent-ink': surface }
}

/** Both palettes as CSS variables; main.css picks one of them by appearance, without JavaScript. */
export function themeVars(theme: Theme | null | undefined, fallback: Theme = STAGE): Record<string, string> {
  const safe = safeTheme(theme, fallback)
  const vars: Record<string, string> = {}
  for (const mode of ['light', 'dark'] as const) {
    const palette = safe[mode]
    const colors = {
      'bg': palette.bg, 'ink': palette.ink, 'accent': palette.accent, 'accent-ink': palette.accentInk,
      ...inverse(palette, mode === 'dark'),
    }
    for (const [name, color] of Object.entries(colors)) {
      vars[`--${mode}-${name}`] = color
    }
  }
  return vars
}
