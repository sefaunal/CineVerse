<script setup lang="ts">
import type { Actor, Gender } from '#shared/types/api'

const GENDERS = [
  { value: 'FEMALE', label: 'adminActors.female' },
  { value: 'MALE', label: 'adminActors.male' },
  { value: 'OTHER', label: 'adminActors.other' },
] as const satisfies { value: Gender, label: string }[]
const GENDER_LABELS = Object.fromEntries(GENDERS.map(({ value, label }) => [value, label])) as Record<Gender, typeof GENDERS[number]['label']>

definePageMeta({ layout: 'panel', middleware: 'admin' })
const { t } = useI18n()
const { formatCount } = useFormat()
useSeoMeta({ title: () => t('admin.pageTitle', { section: t('admin.actors') }), robots: 'noindex' })

const api = useApi()
const { q, page, error, data: actors, refresh, goTo } = await useAdminList('admin-actors', query => api.actors.list(query))
const workspace = useTemplateRef('workspace')
const editing = ref(false)
const actor = ref<Actor | null>(null)
const name = ref('')
const gender = ref<Gender | null>(null)
const image = ref<File | null>(null)
const { notice, notify, clearNotice } = useNotice()
const confirming = ref(false)
const form = reactive(useForm())
const removal = reactive(useForm())

function edit(target: Actor | null) {
  actor.value = target
  name.value = target?.name ?? ''
  gender.value = target?.gender ?? null
  image.value = null
  form.errors = {}
  form.message = ''
  editing.value = true
}

function open(target: Actor | null) {
  clearNotice()
  edit(target)
  workspace.value?.focusEditor()
}

async function save() {
  clearNotice()
  const current = actor.value
  const input = { name: name.value, gender: gender.value as Gender }
  const saved = await form.submit(() => current ? api.actors.update(current.id, input, image.value) : api.actors.create(input, image.value))
  if (saved) {
    edit(saved)
    notify(() => t(current ? 'common.itemSaved' : 'common.itemAdded', { name: saved.name }))
    await refresh()
  }
}

async function remove() {
  const target = actor.value
  const done = target && await removal.submit(async () => {
    await api.actors.remove(target.id)
    return true
  })
  if (done) {
    confirming.value = false
    editing.value = false
    notify(() => t('common.itemDeleted', { name: target.name }))
    await refresh()
  }
}
</script>

<template>
  <AdminWorkspace ref="workspace" :title="t('admin.actors')" :editing="editing" :editor-label="actor ? t('adminActors.edit') : t('adminActors.add')" @close="editing = false">
    <template #actions>
      <label for="actor-filter" class="sr-only">{{ t('adminActors.filter') }}</label>
      <input id="actor-filter" v-model="q" type="search" :placeholder="t('adminActors.filter')" maxlength="100" class="field w-full! sm:w-56!">
      <button type="button" class="btn btn-danger min-h-12!" @click="open(null)">{{ t('adminActors.add') }}</button>
    </template>

    <FormMessage :message="error" />
    <table v-if="actors.items.length" class="table">
      <thead><tr><th scope="col">{{ t('adminActors.name') }}</th><th scope="col">{{ t('adminActors.gender') }}</th></tr></thead>
      <tbody>
        <tr v-for="item in actors.items" :key="item.id" :class="editing && item.id === actor?.id && 'bg-selected'">
          <th scope="row">
            <button type="button" class="flex w-full items-center gap-3.5 text-left font-bold hover:underline" :aria-pressed="editing && item.id === actor?.id" @click="open(item)">
              <ActorPhoto :actor="item" class="h-15 w-12 flex-none rounded-md" /><span class="min-w-0 wrap-anywhere">{{ item.name }}</span>
            </button>
          </th>
          <td>{{ t(GENDER_LABELS[item.gender]) }}</td>
        </tr>
      </tbody>
    </table>
    <p role="status" class="mt-4">
      {{ (!editing && notice) || (actors.totalItems ? t('adminActors.hint', { count: formatCount(actors.totalItems) }, actors.totalItems) : q ? t('adminActors.noMatch') : t('adminActors.none')) }}
    </p>
    <PagerNav :page="page" :total-pages="actors.totalPages" @change="goTo" />

    <template #editor>
      <form class="grid gap-4" method="post" novalidate @submit.prevent="save">
        <h2 class="display text-5xl leading-none wrap-anywhere">{{ actor?.name ?? t('adminActors.new') }}</h2>
        <ImageInput v-model="image" :label="actor?.photoUrl ? t('adminActors.changePhoto') : t('adminActors.choosePhoto')" :current-url="actor?.photoUrl ?? null" shape="aspect-4/5" :error="form.errors.image" />
        <FormField v-model="name" :label="t('adminActors.fieldName')" maxlength="150" required :error="form.errors.name" />
        <fieldset>
          <legend class="mb-1.5 font-semibold">{{ t('adminActors.gender') }}</legend>
          <div class="flex flex-wrap gap-2">
            <label
              v-for="option in GENDERS" :key="option.value"
              class="chip border-2 border-current has-checked:border-ink has-checked:bg-ink has-checked:text-bg has-focus-visible:outline-3 has-focus-visible:outline-offset-3"
            ><input v-model="gender" type="radio" name="gender" :value="option.value" class="sr-only">{{ t(option.label) }}</label>
          </div>
          <FieldError v-if="form.errors.gender" :message="form.errors.gender" />
        </fieldset>
        <FormMessage :message="form.message" />
        <p role="status" class="font-semibold">{{ notice }}</p>
        <div class="flex flex-wrap gap-2.5">
          <button type="submit" class="btn btn-ink" :disabled="form.blocked">{{ form.pending ? t('common.saving') : t('common.save') }}</button>
          <button type="button" class="btn btn-line" @click="edit(actor)">{{ t('common.revert') }}</button>
          <button v-if="actor" type="button" class="btn btn-line" @click="confirming = true">{{ t('adminActors.delete') }}</button>
        </div>
      </form>
      <ConfirmDialog v-model:open="confirming" :title="t('adminActors.confirmTitle')" :action="t('adminActors.delete')" :pending="removal.pending" :error="removal.message" @confirm="remove">
        <p>{{ t('adminActors.confirmText', { name: actor?.name ?? '' }) }}</p>
      </ConfirmDialog>
    </template>
  </AdminWorkspace>
</template>
