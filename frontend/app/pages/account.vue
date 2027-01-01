<script setup lang="ts">
import { clearDrafts } from '~/utils/commentDraft'

definePageMeta({ middleware: 'auth' })
const { t } = useI18n()
const { initialOf } = useFormat()
useSeoMeta({ title: () => t('account.title'), robots: 'noindex' })

const api = useApi()
const me = useMe()
// When the session ends, `me` becomes empty; the last details stay until the login page takes over.
const user = ref(me.value!)
/** Logging out and closing the account lead home; the watcher below must not step in and redirect to the login page. */
let leaving = false
watch(me, (value) => {
  if (value) {
    user.value = value
  }
  else if (!leaving) {
    void navigateTo('/login')
  }
})

const profile = reactive({ firstName: user.value.firstName, lastName: user.value.lastName, email: user.value.email, password: '' })
const passwords = reactive({ currentPassword: '', newPassword: '' })
const closing = reactive({ open: false, password: '' })
const saved = reactive({ profile: false, password: false, avatar: false })
const profileForm = reactive(useForm())
const passwordForm = reactive(useForm())
const avatarForm = reactive(useForm())
const closeForm = reactive(useForm())
const logoutForm = reactive(useForm())

async function saveProfile() {
  saved.profile = false
  const updated = await profileForm.submit(() => api.account.update({ ...profile }))
  if (updated) {
    me.value = updated
    profile.password = ''
    saved.profile = true
  }
}

async function savePassword() {
  saved.password = false
  const done = await passwordForm.submit(async () => {
    await api.account.changePassword(passwords.currentPassword, passwords.newPassword)
    return true
  })
  if (done) {
    Object.assign(passwords, { currentPassword: '', newPassword: '' })
    saved.password = true
  }
}

async function saveAvatar(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  saved.avatar = false
  const updated = file && await avatarForm.submit(() => api.account.changeAvatar(file))
  if (updated) {
    me.value = updated
    saved.avatar = true
  }
  // Lets the same file be chosen again.
  input.value = ''
}

async function closeAccount() {
  const done = await closeForm.submit(async () => {
    await api.account.deactivate(closing.password)
    return true
  })
  if (done) {
    leaving = true
    clearDrafts()
    await navigateTo('/')
    me.value = null
  }
}

async function logout() {
  const done = await logoutForm.submit(async () => {
    await api.auth.logout()
    return true
  })
  if (done) {
    leaving = true
    clearDrafts()
    await navigateTo('/')
    me.value = null
  }
}
</script>

<template>
  <div>
    <PageBand :title="t('account.greeting', { name: user.firstName })">
      <div class="mt-7 flex flex-wrap gap-3">
        <NuxtLink v-if="user.role === 'ADMIN'" to="/admin/movies" class="btn btn-ink">{{ t('account.panel') }}</NuxtLink>
        <button type="button" class="btn btn-line" :disabled="logoutForm.pending" @click="logout">{{ t('account.logout') }}</button>
      </div>
      <FormMessage class="mt-3" :message="logoutForm.message" />
    </PageBand>

    <div class="gutter grid max-w-6xl gap-x-20 gap-y-14 py-12 lg:grid-cols-2">
      <section aria-labelledby="profile-title">
        <h2 id="profile-title" class="display mb-5 text-5xl leading-none">{{ t('account.profile') }}</h2>
        <div class="mb-6 flex items-center gap-4">
          <span class="grid size-24 shrink-0 place-items-center overflow-hidden rounded-full bg-ink text-bg">
            <img v-if="user.avatarUrl" :src="user.avatarUrl" :alt="t('account.photoAlt')" class="size-full object-cover">
            <span v-else class="display text-6xl" aria-hidden="true">{{ initialOf(user.firstName) }}</span>
          </span>
          <div>
            <label class="btn btn-sm btn-line cursor-pointer has-focus-visible:outline-3 has-focus-visible:outline-offset-3">
              {{ avatarForm.pending ? t('account.uploading') : t('account.choosePhoto') }}
              <input type="file" accept="image/jpeg,image/png" class="sr-only" :disabled="avatarForm.pending" @change="saveAvatar">
            </label>
            <p class="mt-1 text-sm">{{ t('common.imageRules') }}</p>
          </div>
        </div>
        <FormMessage class="mb-4" :message="avatarForm.message" />
        <p role="status" class="font-semibold" :class="saved.avatar && 'mb-4'">{{ saved.avatar ? t('account.photoChanged') : '' }}</p>
        <form class="grid gap-4" method="post" novalidate @submit.prevent="saveProfile">
          <FormField v-model="profile.firstName" :label="t('auth.firstName')" autocomplete="given-name" maxlength="75" :error="profileForm.errors.firstName" />
          <FormField v-model="profile.lastName" :label="t('auth.lastName')" autocomplete="family-name" maxlength="75" :error="profileForm.errors.lastName" />
          <FormField v-model="profile.email" :label="t('auth.email')" type="email" autocomplete="email" maxlength="75" :error="profileForm.errors.email" />
          <FormField v-model="profile.password" :label="t('account.confirmPassword')" type="password" autocomplete="current-password" :error="profileForm.errors.password" />
          <FormMessage :message="Object.keys(profileForm.errors).length ? '' : profileForm.message" />
          <div class="flex flex-wrap items-center gap-4">
            <button type="submit" class="btn btn-accent" :disabled="profileForm.blocked">{{ t('account.saveProfile') }}</button>
            <p role="status" class="font-semibold">{{ saved.profile ? t('account.profileSaved') : '' }}</p>
          </div>
        </form>
      </section>

      <div class="grid content-start gap-14">
        <section aria-labelledby="password-title">
          <h2 id="password-title" class="display mb-5 text-5xl leading-none">{{ t('account.password') }}</h2>
          <form class="grid gap-4" method="post" novalidate @submit.prevent="savePassword">
            <input type="text" :value="user.username" autocomplete="username" hidden>
            <FormField v-model="passwords.currentPassword" :label="t('account.currentPassword')" type="password" autocomplete="current-password" :error="passwordForm.errors.currentPassword" />
            <FormField v-model="passwords.newPassword" :label="t('account.newPassword')" type="password" autocomplete="new-password" :hint="t('auth.passwordHint')" :error="passwordForm.errors.newPassword" />
            <FormMessage :message="Object.keys(passwordForm.errors).length ? '' : passwordForm.message" />
            <div class="flex flex-wrap items-center gap-4">
              <button type="submit" class="btn btn-accent" :disabled="passwordForm.blocked">{{ t('account.changePassword') }}</button>
              <p role="status" class="font-semibold">{{ saved.password ? t('account.passwordChanged') : '' }}</p>
            </div>
          </form>
        </section>

        <section aria-labelledby="close-title">
          <h2 id="close-title" class="display mb-3 text-5xl leading-none">{{ t('account.close') }}</h2>
          <p class="mb-5 max-w-md">{{ t('account.closeText') }}</p>
          <button type="button" class="btn btn-line" @click="closing.open = true">{{ t('account.closeMine') }}</button>
        </section>
      </div>
    </div>

    <ConfirmDialog
      v-model:open="closing.open" :title="t('account.closeTitle')" :action="t('account.close')" :pending="closeForm.pending"
      :error="closeForm.errors.password ? '' : closeForm.message" @confirm="closeAccount"
    >
      <p class="mb-4">{{ t('account.closeWarning') }}</p>
      <FormField v-model="closing.password" :label="t('account.yourPassword')" type="password" autocomplete="current-password" :error="closeForm.errors.password" />
    </ConfirmDialog>
  </div>
</template>
