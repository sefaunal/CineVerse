<script setup lang="ts">
definePageMeta({ middleware: 'guest' })
const { t } = useI18n()
useSeoMeta({ title: () => t('auth.register'), robots: 'noindex' })

const api = useApi()
const route = useRoute()
const form = reactive({ firstName: '', lastName: '', username: '', email: '', password: '' })
const { blocked, message, errors, submit } = useForm()

async function register() {
  const user = await submit(() => api.auth.register({ ...form }))
  if (user) {
    await navigateTo({ path: '/login', query: { registered: '1', ...(route.query.next && { next: route.query.next }) } })
  }
}
</script>

<template>
  <AuthFrame :title="t('auth.register')">
    <form class="grid gap-4" method="post" novalidate @submit.prevent="register">
      <div class="grid gap-4 sm:grid-cols-2">
        <FormField v-model="form.firstName" :label="t('auth.firstName')" name="firstName" autocomplete="given-name" maxlength="75" required :error="errors.firstName" />
        <FormField v-model="form.lastName" :label="t('auth.lastName')" name="lastName" autocomplete="family-name" maxlength="75" required :error="errors.lastName" />
      </div>
      <FormField v-model="form.username" :label="t('auth.username')" name="username" autocomplete="username" autocapitalize="none" spellcheck="false" maxlength="75" required :hint="t('auth.usernameHint')" :error="errors.username" />
      <FormField v-model="form.email" :label="t('auth.email')" type="email" name="email" autocomplete="email" maxlength="75" required :error="errors.email" />
      <FormField v-model="form.password" :label="t('auth.password')" type="password" name="password" autocomplete="new-password" required :hint="t('auth.passwordHint')" :error="errors.password" />
      <FormMessage :message="Object.keys(errors).length ? '' : message" />
      <button type="submit" class="btn btn-accent" :disabled="blocked">{{ t('auth.create') }}</button>
    </form>
    <p class="mt-6">{{ t('auth.haveAccount') }} <NuxtLink to="/login" class="inline-flex min-h-11 items-center font-bold underline underline-offset-3">{{ t('auth.login') }}</NuxtLink></p>
  </AuthFrame>
</template>
