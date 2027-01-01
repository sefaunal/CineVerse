/** For navigation only; the backend enforces access. */
export default defineNuxtRouteMiddleware((to) => {
  if (!useMe().value) {
    return navigateTo({ path: '/login', query: { next: to.fullPath } })
  }
})
