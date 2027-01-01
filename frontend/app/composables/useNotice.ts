/** A status line such as "Saved". It keeps how the text is made, so it follows a change of language. */
export function useNotice() {
  const make = shallowRef<(() => string) | null>(null)
  return {
    notice: computed(() => make.value?.() ?? ''),
    notify: (text: () => string) => { make.value = text },
    clearNotice: () => { make.value = null },
  }
}
