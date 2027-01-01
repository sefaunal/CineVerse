<script setup lang="ts">
import type { AdminUser, UserStatus } from '#shared/types/api'
import { formatCount, formatDate } from '~/utils/format'

const STATUS_LABELS: Record<UserStatus, string> = { ACTIVE: 'Etkin', BANNED: 'Engelli', DEACTIVATED: 'Kapatılmış' }

definePageMeta({ layout: 'panel', middleware: 'admin' })
useSeoMeta({ title: 'Üyeler, yönetim', robots: 'noindex' })

const api = useApi()
const me = useMe()
const role = ref('')
const status = ref('')
const { q, page, error, data: users, refresh, goTo } = await useAdminList('admin-users', query =>
  api.users.list({ ...query, role: role.value, status: status.value }))
watch([role, status], () => goTo(0))

interface Change {
  user: AdminUser
  title: string
  text: string
  action: string
  run: () => Promise<AdminUser>
}
const change = ref<Change | null>(null)
const confirming = computed({ get: () => change.value !== null, set: (open) => { if (!open) change.value = null } })
const notice = ref('')
const form = reactive(useForm())

function ask(next: Change) {
  form.message = ''
  change.value = next
}

const askRole = (user: AdminUser) => ask(user.role === 'ADMIN'
  ? { user, title: 'Yöneticilik alınsın mı?', text: 'yönetim paneline giremez.', action: 'Yöneticiliği al', run: () => api.users.changeRole(user.id, 'USER') }
  : { user, title: 'Yönetici yapılsın mı?', text: 'film, oyuncu ve üyeleri yönetebilir.', action: 'Yönetici yap', run: () => api.users.changeRole(user.id, 'ADMIN') })

const askStatus = (user: AdminUser) => ask(user.status === 'ACTIVE'
  ? { user, title: 'Üye engellensin mi?', text: 'oturumu hemen kapanır ve giriş yapamaz.', action: 'Engelle', run: () => api.users.changeStatus(user.id, 'BANNED') }
  : { user, title: 'Hesap açılsın mı?', text: 'yeniden giriş yapabilir.', action: 'Hesabı aç', run: () => api.users.changeStatus(user.id, 'ACTIVE') })

async function apply() {
  const current = change.value
  const updated = current && await form.submit(current.run)
  if (updated) {
    change.value = null
    notice.value = `${updated.username}: ${updated.role === 'ADMIN' ? 'yönetici' : 'üye'}, ${STATUS_LABELS[updated.status].toLocaleLowerCase('tr')}.`
    await refresh()
  }
}
</script>

<template>
  <main class="px-[clamp(16px,3vw,40px)] py-8">
    <div class="mb-5 flex flex-wrap items-center gap-x-4 gap-y-3">
      <h1 class="display mr-auto text-[56px] leading-none">Üyeler</h1>
      <label for="user-filter" class="sr-only">Üyelerde ara</label>
      <input id="user-filter" v-model="q" type="search" placeholder="Ad, kullanıcı adı, e-posta" maxlength="100" class="field w-full! sm:w-64!">
      <label for="user-role" class="sr-only">Role göre süz</label>
      <select id="user-role" v-model="role" class="field w-auto!">
        <option value="">Tüm roller</option><option value="ADMIN">Yönetici</option><option value="USER">Üye</option>
      </select>
      <label for="user-status" class="sr-only">Duruma göre süz</label>
      <select id="user-status" v-model="status" class="field w-auto!">
        <option value="">Tüm durumlar</option>
        <option v-for="(label, value) in STATUS_LABELS" :key="value" :value="value">{{ label }}</option>
      </select>
    </div>

    <FormMessage :message="error" />
    <ul class="border-t border-line">
      <li v-for="user in users.items" :key="user.id" class="flex flex-wrap items-center gap-x-5 gap-y-2 border-b border-line py-3.5">
        <UserAvatar :name="user.firstName" :url="user.avatarUrl" />
        <div class="min-w-0 flex-1 basis-56">
          <p class="font-bold wrap-anywhere">{{ user.firstName }} {{ user.lastName }}</p>
          <p class="text-sm wrap-anywhere">{{ user.username }}, {{ user.email }}</p>
        </div>
        <p class="basis-44 text-sm">
          <span class="font-semibold" :class="user.status === 'BANNED' && 'text-danger'">{{ user.role === 'ADMIN' ? 'Yönetici' : 'Üye' }}, {{ STATUS_LABELS[user.status].toLocaleLowerCase('tr') }}</span><br>
          {{ formatDate(user.createdAt) }}
        </p>
        <div class="flex flex-wrap gap-2 sm:basis-[300px] sm:justify-end">
          <p v-if="user.id === me?.id" class="text-sm">Bu sensin</p>
          <template v-else>
            <button type="button" class="btn btn-sm btn-line" :aria-label="`${user.username}: ${user.role === 'ADMIN' ? 'yöneticiliği al' : 'yönetici yap'}`" @click="askRole(user)">
              {{ user.role === 'ADMIN' ? 'Yöneticiliği al' : 'Yönetici yap' }}
            </button>
            <button type="button" class="btn btn-sm btn-line" :aria-label="`${user.username}: ${user.status === 'ACTIVE' ? 'engelle' : 'hesabı aç'}`" @click="askStatus(user)">
              {{ user.status === 'ACTIVE' ? 'Engelle' : 'Hesabı aç' }}
            </button>
          </template>
        </div>
      </li>
    </ul>
    <p role="status" class="mt-4">{{ notice || (users.totalItems ? `${formatCount(users.totalItems)} üye` : 'Eşleşen üye yok.') }}</p>
    <PagerNav :page="page" :total-pages="users.totalPages" @change="goTo" />

    <ConfirmDialog v-model:open="confirming" :title="change?.title ?? ''" :action="change?.action ?? ''" :pending="form.pending" :error="form.message" @confirm="apply">
      <p><strong>{{ change?.user.username }}</strong> {{ change?.text }}</p>
    </ConfirmDialog>
  </main>
</template>
