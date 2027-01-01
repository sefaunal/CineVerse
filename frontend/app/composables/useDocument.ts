/** Language and appearance on the html element, shared by the app and the error page. */
export function useDocument() {
  const { locale } = useI18n()
  const appearance = useAppearance()
  useHead({
    htmlAttrs: { 'lang': locale, 'data-appearance': () => appearance.value ?? undefined },
  })
  useSeoMeta({
    ogLocale: () => (locale.value === 'tr' ? 'tr_TR' : 'en_US'),
  })
}
