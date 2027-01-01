<script setup lang="ts">
import { safeRedirect } from '~/utils/redirect'

definePageMeta({ middleware: 'guest' })
useSeoMeta({ title: 'Giriş yap', robots: 'noindex' })

const api = useApi()
const me = useMe()
const route = useRoute()
const form = reactive({ username: '', password: '', rememberMe: false })
const { blocked, message, errors, submit } = useForm()

async function login() {
  const user = await submit(() => api.auth.login(form.username, form.password, form.rememberMe))
  if (user) {
    me.value = user
    await navigateTo(safeRedirect(route.query.donus), { replace: true })
  }
}
</script>

<template>
  <AuthFrame title="Giriş yap">
    <p v-if="route.query.yeni" role="status" class="mb-5 rounded-[10px] bg-selected px-4 py-3 font-semibold">Hesabın hazır. Şimdi giriş yapabilirsin.</p>
    <form class="grid gap-4" method="post" novalidate @submit.prevent="login">
      <FormField v-model="form.username" label="Kullanıcı adı" name="username" autocomplete="username" autocapitalize="none" spellcheck="false" required :error="errors.username" />
      <FormField v-model="form.password" label="Parola" type="password" name="password" autocomplete="current-password" required :error="errors.password" />
      <label class="flex min-h-11 items-center gap-3 font-semibold">
        <input v-model="form.rememberMe" type="checkbox" class="size-5 accent-night">Beni hatırla
      </label>
      <FormMessage :message="Object.keys(errors).length ? '' : message" />
      <button type="submit" class="btn btn-accent" :disabled="blocked">Giriş yap</button>
    </form>
    <p class="mt-6">Hesabın yok mu? <NuxtLink :to="{ path: '/kayit', query: route.query.donus ? { donus: route.query.donus } : {} }" class="inline-flex min-h-11 items-center font-bold underline underline-offset-3">Kayıt ol</NuxtLink></p>
  </AuthFrame>
</template>
