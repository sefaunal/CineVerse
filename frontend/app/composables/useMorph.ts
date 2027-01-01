/** Tıklanan afişin kimliği. Sayfa geçişinde yalnızca o afiş "poster" adını taşır ve yeni yerine süzülür. */
export function useMorph() {
  const active = useState<string | null>('morph', () => null)
  return {
    mark: (id: string) => { active.value = id },
    nameFor: (id: string) => (active.value === id ? { viewTransitionName: 'poster' } : undefined),
  }
}
