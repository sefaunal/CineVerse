/** Runs before every other request: if the remember-me cookie opens a new session, the rest of the page uses it. */
export default defineNuxtPlugin(async () => {
  const me = useMe()
  try {
    me.value = (await useApi().auth.me()).user
  }
  catch {
    // If the backend is down, the request of the page itself reports it with the error page.
    me.value = null
  }
})
