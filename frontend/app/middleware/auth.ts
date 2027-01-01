/** Yalnızca yönlendirme kolaylığı; yetkiyi backend denetler. */
export default defineNuxtRouteMiddleware((to) => {
  if (!useMe().value) {
    return navigateTo({ path: '/giris', query: { donus: to.fullPath } })
  }
})
