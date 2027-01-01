import type { Theme } from '#shared/types/api'

/** Film dışı sayfalar: beyaz zemin. */
export const NEUTRAL: Theme = { bg: '#ffffff', ink: '#1c0a12', accent: '#c01a27', accentInk: '#ffffff' }
/** Film dışı ama tam ekran renkli sayfalar: boş katalog, oyuncu, hata. */
export const NIGHT: Theme = { bg: '#1c0a12', ink: '#ffeadb', accent: '#ffeadb', accentInk: '#1c0a12' }

const HEX = /^#[0-9a-f]{6}$/i

function luminance(hex: string): number {
  const [r, g, b] = [1, 3, 5].map((start) => {
    const value = Number.parseInt(hex.slice(start, start + 2), 16) / 255
    return value <= 0.04045 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4
  }) as [number, number, number]
  return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

export function contrast(first: string, second: string): number {
  const a = luminance(first)
  const b = luminance(second)
  return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05)
}

/** Renkler style özniteliğine yazıldığı için #rrggbb olmayan tek bir değer bile bütün temayı geçersiz kılar. */
export function safeTheme(theme: Theme | null | undefined, fallback: Theme = NIGHT): Theme {
  return theme && [theme.bg, theme.ink, theme.accent, theme.accentInk].every(color => HEX.test(color))
    ? theme
    : fallback
}

/**
 * CSS değişkenleri. Sözleşme yalnızca ink/bg ve accentInk/accent karşıtlığını garanti eder; vurgu rengi zeminin
 * ya da ters bölümün üstünde seçilemeyecek kadar yakınsa yerine yazı rengi geçer.
 */
export function themeVars(theme: Theme | null | undefined, fallback: Theme = NIGHT): Record<string, string> {
  const { bg, ink, accent, accentInk } = safeTheme(theme, fallback)
  const onBg = contrast(accent, bg) >= 3
  const onInk = contrast(accent, ink) >= 3
  return {
    '--bg': bg,
    '--ink': ink,
    '--accent': onBg ? accent : ink,
    '--accent-ink': onBg ? accentInk : bg,
    '--accent-inverse': onInk ? accent : bg,
    '--accent-inverse-ink': onInk ? accentInk : ink,
  }
}
