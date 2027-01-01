const PREFIX = 'yorum-taslagi:'

/** Depolama kapalı ya da dolu olabilir (ör. gizli pencere); taslak saklanamazsa yazmak yine de mümkün olmalı. */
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
