import type { MaybeRefOrGetter } from 'vue'
import type { Theme } from '#shared/types/api'
import { NEUTRAL, safeTheme, themeVars } from '~/utils/theme'

/** Dresses the whole interface in the given colours. When the page closes, the previous theme returns. */
export function usePageTheme(theme: MaybeRefOrGetter<Theme | null | undefined>, fallback: Theme = NEUTRAL) {
  const appearance = useAppearance()
  const colors = computed(() => safeTheme(toValue(theme), fallback))
  useHead({
    htmlAttrs: {
      style: () => Object.entries(themeVars(colors.value, fallback)).map(([name, value]) => `${name}:${value}`).join(';'),
    },
    meta: [
      { name: 'theme-color', media: '(prefers-color-scheme: light)', content: () => colors.value[appearance.value ?? 'light'].bg },
      { name: 'theme-color', media: '(prefers-color-scheme: dark)', content: () => colors.value[appearance.value ?? 'dark'].bg },
    ],
  })
}
