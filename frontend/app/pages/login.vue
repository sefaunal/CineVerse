<script setup lang="ts">
import { safeRedirect } from '~/utils/redirect'

definePageMeta({ middleware: 'guest' })
const { t } = useI18n()
useSeoMeta({ title: () => t('auth.login'), robots: 'noindex' })

const api = useApi()
const me = useMe()
const route = useRoute()
const form = reactive({ username: '', password: '', rememberMe: false })
const { blocked, message, errors, submit } = useForm()

async function login() {
  const user = await submit(() => api.auth.login(form.username, form.password, form.rememberMe))
  if (user) {
    me.value = user
    await navigateTo(safeRedirect(route.query.next), { replace: true })
  }
}
</script>

<template>
  <AuthFrame :title="t('auth.login')">
    <p v-if="route.query.registered" role="status" class="mb-5 rounded-[10px] bg-selected px-4 py-3 font-semibold">{{ t('auth.ready') }}</p>
    <form class="grid gap-4" method="post" novalidate @submit.prevent="login">
      <FormField v-model="form.username" :label="t('auth.username')" name="username" autocomplete="username" autocapitalize="none" spellcheck="false" required :error="errors.username" />
      <FormField v-model="form.password" :label="t('auth.password')" type="password" name="password" autocomplete="current-password" required :error="errors.password" />
      <label class="flex min-h-11 items-center gap-3 font-semibold">
        <input v-model="form.rememberMe" type="checkbox" class="size-5 accent-accent">{{ t('auth.remember') }}
      </label>
      <FormMessage :message="Object.keys(errors).length ? '' : message" />
      <button type="submit" class="btn btn-accent" :disabled="blocked">{{ t('auth.login') }}</button>
    </form>
    <p class="mt-6">{{ t('auth.noAccount') }} <NuxtLink :to="{ path: '/register', query: route.query.next ? { next: route.query.next } : {} }" class="inline-flex min-h-11 items-center font-bold underline underline-offset-3">{{ t('auth.register') }}</NuxtLink></p>
  </AuthFrame>
</template>
