<script setup lang="ts">
import type { AdminUser, Role, UserStatus } from '#shared/types/api'

const STATUS_LABELS = {
  ACTIVE: 'adminMembers.statusActive', BANNED: 'adminMembers.statusBanned', DEACTIVATED: 'adminMembers.statusDeactivated',
} as const satisfies Record<UserStatus, string>
const INLINE_STATUS_LABELS = {
  ACTIVE: 'adminMembers.inlineActive', BANNED: 'adminMembers.inlineBanned', DEACTIVATED: 'adminMembers.inlineDeactivated',
} as const satisfies Record<UserStatus, string>
const ROLE_LABELS = { ADMIN: 'adminMembers.roleAdmin', USER: 'adminMembers.roleUser' } as const satisfies Record<Role, string>

definePageMeta({ layout: 'panel', middleware: 'admin' })
const { t } = useI18n()
const { formatCount, formatDate } = useFormat()
useSeoMeta({ title: () => t('admin.pageTitle', { section: t('admin.members') }), robots: 'noindex' })

const api = useApi()
const me = useMe()
const role = ref('')
const status = ref('')
const { q, page, error, data: users, refresh, goTo } = await useAdminList('admin-users', query =>
  api.users.list({ ...query, role: role.value, status: status.value }))
watch([role, status], () => goTo(0))

interface Change {
  title: string
  text: string
  action: string
  run: () => Promise<AdminUser>
}
const change = ref<Change | null>(null)
const confirming = computed({ get: () => change.value !== null, set: (open) => { if (!open) change.value = null } })
const { notice, notify } = useNotice()
const form = reactive(useForm())

function ask(next: Change) {
  form.message = ''
  change.value = next
}

const stateOf = (user: AdminUser) => t('adminMembers.state', { role: t(ROLE_LABELS[user.role]), status: t(INLINE_STATUS_LABELS[user.status]) })
const roleAction = (user: AdminUser) => t(user.role === 'ADMIN' ? 'adminMembers.removeAdmin' : 'adminMembers.makeAdmin')
const statusAction = (user: AdminUser) => t(user.status === 'ACTIVE' ? 'adminMembers.ban' : 'adminMembers.reopen')

function askRole(user: AdminUser) {
  const { username } = user
  ask(user.role === 'ADMIN'
    ? { title: t('adminMembers.removeAdminTitle'), text: t('adminMembers.removeAdminText', { username }), action: roleAction(user), run: () => api.users.changeRole(user.id, 'USER') }
    : { title: t('adminMembers.makeAdminTitle'), text: t('adminMembers.makeAdminText', { username }), action: roleAction(user), run: () => api.users.changeRole(user.id, 'ADMIN') })
}

function askStatus(user: AdminUser) {
  const { username } = user
  ask(user.status === 'ACTIVE'
    ? { title: t('adminMembers.banTitle'), text: t('adminMembers.banText', { username }), action: statusAction(user), run: () => api.users.changeStatus(user.id, 'BANNED') }
    : { title: t('adminMembers.reopenTitle'), text: t('adminMembers.reopenText', { username }), action: statusAction(user), run: () => api.users.changeStatus(user.id, 'ACTIVE') })
}

async function apply() {
  const current = change.value
  const updated = current && await form.submit(current.run)
  if (updated) {
    change.value = null
    notify(() => t('adminMembers.updated', { username: updated.username, state: stateOf(updated) }))
    await refresh()
  }
}
</script>

<template>
  <main class="px-[clamp(16px,3vw,40px)] py-8">
    <div class="mb-5 flex flex-wrap items-center gap-x-4 gap-y-3">
      <h1 class="display mr-auto text-[56px] leading-none">{{ t('admin.members') }}</h1>
      <label for="user-filter" class="sr-only">{{ t('adminMembers.filterLabel') }}</label>
      <input id="user-filter" v-model="q" type="search" :placeholder="t('adminMembers.filter')" maxlength="100" class="field w-full! sm:w-64!">
      <label for="user-role" class="sr-only">{{ t('adminMembers.roleFilter') }}</label>
      <select id="user-role" v-model="role" class="field w-auto!">
        <option value="">{{ t('adminMembers.anyRole') }}</option><option value="ADMIN">{{ t('adminMembers.roleAdmin') }}</option><option value="USER">{{ t('adminMembers.roleUser') }}</option>
      </select>
      <label for="user-status" class="sr-only">{{ t('adminMembers.statusFilter') }}</label>
      <select id="user-status" v-model="status" class="field w-auto!">
        <option value="">{{ t('adminMembers.anyStatus') }}</option>
        <option v-for="(label, value) in STATUS_LABELS" :key="value" :value="value">{{ t(label) }}</option>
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
          <span class="font-semibold" :class="user.status === 'BANNED' && 'text-danger-text'">{{ stateOf(user) }}</span><br>
          {{ formatDate(user.createdAt) }}
        </p>
        <div class="flex flex-wrap gap-2 sm:basis-[300px] sm:justify-end">
          <p v-if="user.id === me?.id" class="text-sm">{{ t('adminMembers.you') }}</p>
          <template v-else>
            <button type="button" class="btn btn-sm btn-line" :aria-label="t('common.labelled', { label: roleAction(user), value: user.username })" @click="askRole(user)">
              {{ roleAction(user) }}
            </button>
            <button type="button" class="btn btn-sm btn-line" :aria-label="t('common.labelled', { label: statusAction(user), value: user.username })" @click="askStatus(user)">
              {{ statusAction(user) }}
            </button>
          </template>
        </div>
      </li>
    </ul>
    <p role="status" class="mt-4">{{ notice || (t('adminMembers.count', { count: formatCount(users.totalItems) }, users.totalItems)) }}</p>
    <PagerNav :page="page" :total-pages="users.totalPages" @change="goTo" />

    <ConfirmDialog v-model:open="confirming" :title="change?.title ?? ''" :action="change?.action ?? ''" :pending="form.pending" :error="form.message" @confirm="apply">
      <p>{{ change?.text }}</p>
    </ConfirmDialog>
  </main>
</template>
