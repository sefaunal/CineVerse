const PREFIX = 'comment-draft:'

/** Storage may be off or full, for example in a private window; writing must still work without a saved draft. */
function attempt<T>(action: () => T): T | undefined {
  try {
    return action()
  }
  catch {
    return undefined
  }
}

export const readDraft = (movieId: string): string => attempt(() => sessionStorage.getItem(PREFIX + movieId)) ?? ''

export const saveDraft = (movieId: string, text: string): void => {
  attempt(() => (text ? sessionStorage.setItem(PREFIX + movieId, text) : sessionStorage.removeItem(PREFIX + movieId)))
}

export const clearDrafts = (): void => {
  attempt(() => Object.keys(sessionStorage).filter(key => key.startsWith(PREFIX)).forEach(key => sessionStorage.removeItem(key)))
}
