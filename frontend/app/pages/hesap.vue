<script setup lang="ts">
import { clearDrafts } from '~/utils/commentDraft'

definePageMeta({ middleware: 'auth' })
useSeoMeta({ title: 'Hesabım', robots: 'noindex' })

const api = useApi()
const me = useMe()
// Oturum düşerse me boşalır; sayfa giriş ekranına geçene kadar son bilgiler kalır.
const user = ref(me.value!)
/** Çıkış ve hesap kapatma ana sayfaya gider; aşağıdaki izleyici araya girip girişe yönlendirmesin. */
let leaving = false
watch(me, (value) => {
  if (value) {
    user.value = value
  }
  else if (!leaving) {
    void navigateTo('/giris')
  }
})

const profile = reactive({ firstName: user.value.firstName, lastName: user.value.lastName, email: user.value.email, password: '' })
const passwords = reactive({ currentPassword: '', newPassword: '' })
const closing = reactive({ open: false, password: '' })
const saved = reactive({ profile: '', password: '', avatar: '' })
const profileForm = reactive(useForm())
const passwordForm = reactive(useForm())
const avatarForm = reactive(useForm())
const closeForm = reactive(useForm())
const logoutForm = reactive(useForm())

async function saveProfile() {
  saved.profile = ''
  const updated = await profileForm.submit(() => api.account.update({ ...profile }))
  if (updated) {
    me.value = updated
    profile.password = ''
    saved.profile = 'Bilgilerin kaydedildi.'
  }
}

async function savePassword() {
  saved.password = ''
  const done = await passwordForm.submit(async () => {
    await api.account.changePassword(passwords.currentPassword, passwords.newPassword)
    return true
  })
  if (done) {
    Object.assign(passwords, { currentPassword: '', newPassword: '' })
    saved.password = 'Parolan değişti. Diğer cihazlardaki oturumların kapatıldı.'
  }
}

async function saveAvatar(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  saved.avatar = ''
  const updated = file && await avatarForm.submit(() => api.account.changeAvatar(file))
  if (updated) {
    me.value = updated
    saved.avatar = 'Fotoğrafın değişti.'
  }
  // Aynı dosya yeniden seçilebilsin.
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
    <PageBand :title="`Merhaba ${user.firstName}`">
      <div class="mt-7 flex flex-wrap gap-3">
        <NuxtLink v-if="user.role === 'ADMIN'" to="/yonetim/filmler" class="btn btn-ink">Yönetim paneli</NuxtLink>
        <button type="button" class="btn btn-line" :disabled="logoutForm.pending" @click="logout">Çıkış yap</button>
      </div>
      <FormMessage class="mt-3" :message="logoutForm.message" />
    </PageBand>

    <div class="gutter grid max-w-6xl gap-x-20 gap-y-14 py-12 lg:grid-cols-2">
      <section aria-labelledby="profile-title">
        <h2 id="profile-title" class="display mb-5 text-5xl leading-none">Bilgilerin</h2>
        <div class="mb-6 flex items-center gap-4">
          <span class="grid size-24 shrink-0 place-items-center overflow-hidden rounded-full bg-night text-cream">
            <img v-if="user.avatarUrl" :src="user.avatarUrl" alt="Profil fotoğrafın" class="size-full object-cover">
            <span v-else class="display text-6xl" aria-hidden="true">{{ user.firstName.slice(0, 1) }}</span>
          </span>
          <div>
            <label class="btn btn-sm btn-line cursor-pointer has-focus-visible:outline-3 has-focus-visible:outline-offset-3">
              {{ avatarForm.pending ? 'Yükleniyor' : 'Fotoğraf seç' }}
              <input type="file" accept="image/jpeg,image/png" class="sr-only" :disabled="avatarForm.pending" @change="saveAvatar">
            </label>
            <p class="mt-1 text-sm">JPEG ya da PNG, en çok 15 MB</p>
          </div>
        </div>
        <FormMessage class="mb-4" :message="avatarForm.message" />
        <p role="status" class="font-semibold" :class="saved.avatar && 'mb-4'">{{ saved.avatar }}</p>
        <form class="grid gap-4" method="post" novalidate @submit.prevent="saveProfile">
          <FormField v-model="profile.firstName" label="Ad" autocomplete="given-name" maxlength="75" :error="profileForm.errors.firstName" />
          <FormField v-model="profile.lastName" label="Soyad" autocomplete="family-name" maxlength="75" :error="profileForm.errors.lastName" />
          <FormField v-model="profile.email" label="E-posta" type="email" autocomplete="email" maxlength="75" :error="profileForm.errors.email" />
          <FormField v-model="profile.password" label="Onay için parolan" type="password" autocomplete="current-password" :error="profileForm.errors.password" />
          <FormMessage :message="Object.keys(profileForm.errors).length ? '' : profileForm.message" />
          <div class="flex flex-wrap items-center gap-4">
            <button type="submit" class="btn btn-accent" :disabled="profileForm.blocked">Bilgileri kaydet</button>
            <p role="status" class="font-semibold">{{ saved.profile }}</p>
          </div>
        </form>
      </section>

      <div class="grid content-start gap-14">
        <section aria-labelledby="password-title">
          <h2 id="password-title" class="display mb-5 text-5xl leading-none">Parola</h2>
          <form class="grid gap-4" method="post" novalidate @submit.prevent="savePassword">
            <input type="text" :value="user.username" autocomplete="username" hidden>
            <FormField v-model="passwords.currentPassword" label="Mevcut parola" type="password" autocomplete="current-password" :error="passwordForm.errors.currentPassword" />
            <FormField v-model="passwords.newPassword" label="Yeni parola" type="password" autocomplete="new-password" hint="En az 8 karakter" :error="passwordForm.errors.newPassword" />
            <FormMessage :message="Object.keys(passwordForm.errors).length ? '' : passwordForm.message" />
            <div class="flex flex-wrap items-center gap-4">
              <button type="submit" class="btn btn-accent" :disabled="passwordForm.blocked">Parolayı değiştir</button>
              <p role="status" class="font-semibold">{{ saved.password }}</p>
            </div>
          </form>
        </section>

        <section aria-labelledby="close-title">
          <h2 id="close-title" class="display mb-3 text-5xl leading-none">Hesabı kapat</h2>
          <p class="mb-5 max-w-md">Hesabın kapanır ve giriş yapamazsın. Yazdığın yorumlar kalır.</p>
          <button type="button" class="btn btn-line" @click="closing.open = true">Hesabımı kapat</button>
        </section>
      </div>
    </div>

    <ConfirmDialog
      v-model:open="closing.open" title="Hesabın kapatılsın mı?" action="Hesabı kapat" :pending="closeForm.pending"
      :error="closeForm.errors.password ? '' : closeForm.message" @confirm="closeAccount"
    >
      <p class="mb-4">Yeniden açılması için bir yöneticiye başvurman gerekir.</p>
      <FormField v-model="closing.password" label="Parolan" type="password" autocomplete="current-password" :error="closeForm.errors.password" />
    </ConfirmDialog>
  </div>
</template>
