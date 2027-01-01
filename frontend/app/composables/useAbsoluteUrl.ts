import type { MaybeRefOrGetter } from 'vue'

/** Share cards do not accept relative addresses. */
export function useAbsoluteUrl(path: MaybeRefOrGetter<string | null | undefined>) {
  const base = useRuntimeConfig().public.siteUrl || useRequestURL().origin
  return () => {
    const value = toValue(path)
    return value ? new URL(value, base).href : undefined
  }
}
