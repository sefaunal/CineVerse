import type { MaybeRefOrGetter } from 'vue'

/** Paylaşım kartları göreli adres kabul etmez. */
export function useAbsoluteUrl(path: MaybeRefOrGetter<string | null | undefined>) {
  const base = useRuntimeConfig().public.siteUrl || useRequestURL().origin
  return () => {
    const value = toValue(path)
    return value ? new URL(value, base).href : undefined
  }
}
