/** Id of the clicked poster. During a page change only that one is named "poster" and glides to its new place. */
export function useMorph() {
  const active = useState<string | null>('morph', () => null)
  return {
    mark: (id: string) => { active.value = id },
    nameFor: (id: string) => (active.value === id ? { viewTransitionName: 'poster' } : undefined),
  }
}
