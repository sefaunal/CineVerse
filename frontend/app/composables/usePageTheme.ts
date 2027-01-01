import type { MaybeRefOrGetter } from 'vue'
import type { Theme } from '#shared/types/api'
import { NEUTRAL, safeTheme, themeVars } from '~/utils/theme'

/** Bütün arayüzü verilen renklere büründürür. Sayfa kapanınca önceki tema geri gelir. */
export function usePageTheme(theme: MaybeRefOrGetter<Theme | null | undefined>, fallback: Theme = NEUTRAL) {
  useHead({
    htmlAttrs: { style: computed(() => Object.entries(themeVars(toValue(theme), fallback)).map(([name, value]) => `${name}:${value}`).join(';')) },
    meta: [{ name: 'theme-color', content: computed(() => safeTheme(toValue(theme), fallback).bg) }],
  })
}
