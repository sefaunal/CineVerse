/** For navigation only; the backend enforces access. */
export default defineNuxtRouteMiddleware((to) => {
  // If the server already rendered the error page, the browser must not raise the same error again.
  if (useError().value) {
    return
  }
  const me = useMe().value
  if (!me) {
    return navigateTo({ path: '/login', query: { next: to.fullPath } })
  }
  if (me.role !== 'ADMIN') {
    throw createError({ statusCode: 403, fatal: true })
  }
})
