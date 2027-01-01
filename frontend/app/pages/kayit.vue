<script setup lang="ts">
definePageMeta({ middleware: 'guest' })
useSeoMeta({ title: 'Kayıt ol', robots: 'noindex' })

const api = useApi()
const route = useRoute()
const form = reactive({ firstName: '', lastName: '', username: '', email: '', password: '' })
const { blocked, message, errors, submit } = useForm()

async function register() {
  const user = await submit(() => api.auth.register({ ...form }))
  if (user) {
    await navigateTo({ path: '/giris', query: { yeni: '1', ...(route.query.donus && { donus: route.query.donus }) } })
  }
}
</script>

<template>
  <AuthFrame title="Kayıt ol">
    <form class="grid gap-4" method="post" novalidate @submit.prevent="register">
      <div class="grid gap-4 sm:grid-cols-2">
        <FormField v-model="form.firstName" label="Ad" name="firstName" autocomplete="given-name" maxlength="75" required :error="errors.firstName" />
        <FormField v-model="form.lastName" label="Soyad" name="lastName" autocomplete="family-name" maxlength="75" required :error="errors.lastName" />
      </div>
      <FormField v-model="form.username" label="Kullanıcı adı" name="username" autocomplete="username" autocapitalize="none" spellcheck="false" maxlength="75" required hint="Türkçe karakter olmadan: harf, rakam, nokta, tire, alt çizgi" :error="errors.username" />
      <FormField v-model="form.email" label="E-posta" type="email" name="email" autocomplete="email" maxlength="75" required :error="errors.email" />
      <FormField v-model="form.password" label="Parola" type="password" name="password" autocomplete="new-password" required hint="En az 8 karakter" :error="errors.password" />
      <FormMessage :message="Object.keys(errors).length ? '' : message" />
      <button type="submit" class="btn btn-accent" :disabled="blocked">Hesap oluştur</button>
    </form>
    <p class="mt-6">Zaten hesabın var mı? <NuxtLink to="/giris" class="inline-flex min-h-11 items-center font-bold underline underline-offset-3">Giriş yap</NuxtLink></p>
  </AuthFrame>
</template>
