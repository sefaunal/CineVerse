import { safeRedirect } from '~/utils/redirect'

export default defineNuxtRouteMiddleware((to) => {
  if (useMe().value) {
    return navigateTo(safeRedirect(to.query.donus))
  }
})
