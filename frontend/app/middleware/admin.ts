/** Yalnızca yönlendirme kolaylığı; yetkiyi backend denetler. */
export default defineNuxtRouteMiddleware((to) => {
  // Sunucu zaten hata sayfası çizdiyse tarayıcı aynı hatayı yeniden fırlatmasın.
  if (useError().value) {
    return
  }
  const me = useMe().value
  if (!me) {
    return navigateTo({ path: '/giris', query: { donus: to.fullPath } })
  }
  if (me.role !== 'ADMIN') {
    throw createError({ statusCode: 403, message: 'Bu sayfa yalnızca yöneticilere açık.', fatal: true })
  }
})
