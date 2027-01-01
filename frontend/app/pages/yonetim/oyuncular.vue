<script setup lang="ts">
import type { Actor, Gender } from '#shared/types/api'
import { formatCount } from '~/utils/format'

const GENDERS: { value: Gender, label: string }[] = [
  { value: 'FEMALE', label: 'Kadın' }, { value: 'MALE', label: 'Erkek' }, { value: 'OTHER', label: 'Diğer' },
]

definePageMeta({ layout: 'panel', middleware: 'admin' })
useSeoMeta({ title: 'Oyuncular, yönetim', robots: 'noindex' })

const api = useApi()
const { q, page, error, data: actors, refresh, goTo } = await useAdminList('admin-actors', query => api.actors.list(query))
const workspace = useTemplateRef('workspace')
const editing = ref(false)
const actor = ref<Actor | null>(null)
const name = ref('')
const gender = ref<Gender | null>(null)
const image = ref<File | null>(null)
const notice = ref('')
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
  notice.value = ''
  edit(target)
  workspace.value?.focusEditor()
}

async function save() {
  notice.value = ''
  const current = actor.value
  const input = { name: name.value, gender: gender.value as Gender }
  const saved = await form.submit(() => current ? api.actors.update(current.id, input, image.value) : api.actors.create(input, image.value))
  if (saved) {
    edit(saved)
    notice.value = current ? `${saved.name} kaydedildi.` : `${saved.name} eklendi.`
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
    notice.value = `${target.name} silindi.`
    await refresh()
  }
}
</script>

<template>
  <AdminWorkspace ref="workspace" title="Oyuncular" :editing="editing" :editor-label="actor ? 'Oyuncu düzenle' : 'Oyuncu ekle'" @close="editing = false">
    <template #actions>
      <label for="actor-filter" class="sr-only">Oyuncularda ara</label>
      <input id="actor-filter" v-model="q" type="search" placeholder="Oyuncularda ara" maxlength="100" class="field w-full! sm:w-56!">
      <button type="button" class="btn btn-danger min-h-12!" @click="open(null)">Oyuncu ekle</button>
    </template>

    <FormMessage :message="error" />
    <table v-if="actors.items.length" class="table">
      <thead><tr><th scope="col">Oyuncu</th><th scope="col">Cinsiyet</th></tr></thead>
      <tbody>
        <tr v-for="item in actors.items" :key="item.id" :class="editing && item.id === actor?.id && 'bg-selected'">
          <th scope="row">
            <button type="button" class="flex w-full items-center gap-3.5 text-left font-bold hover:underline" :aria-pressed="editing && item.id === actor?.id" @click="open(item)">
              <ActorPhoto :actor="item" class="h-15 w-12 flex-none rounded-md" /><span class="min-w-0 wrap-anywhere">{{ item.name }}</span>
            </button>
          </th>
          <td>{{ GENDERS.find(option => option.value === item.gender)?.label }}</td>
        </tr>
      </tbody>
    </table>
    <p role="status" class="mt-4">
      {{ (!editing && notice) || (actors.totalItems ? `${formatCount(actors.totalItems)} oyuncu. Düzenlemek için bir satır seç.` : q ? 'Eşleşen oyuncu yok.' : 'Henüz oyuncu yok.') }}
    </p>
    <PagerNav :page="page" :total-pages="actors.totalPages" @change="goTo" />

    <template #editor>
      <form class="grid gap-4" method="post" novalidate @submit.prevent="save">
        <h2 class="display text-5xl leading-none wrap-anywhere">{{ actor?.name ?? 'Yeni oyuncu' }}</h2>
        <ImageInput v-model="image" :label="actor?.photoUrl ? 'Fotoğrafı değiştir' : 'Fotoğraf seç'" :current-url="actor?.photoUrl ?? null" shape="aspect-4/5" :error="form.errors.image" />
        <FormField v-model="name" label="Ad soyad" maxlength="150" required :error="form.errors.name" />
        <fieldset>
          <legend class="mb-1.5 font-semibold">Cinsiyet</legend>
          <div class="flex flex-wrap gap-2">
            <label
              v-for="option in GENDERS" :key="option.value"
              class="chip border-2 border-current has-checked:border-ink has-checked:bg-ink has-checked:text-bg has-focus-visible:outline-3 has-focus-visible:outline-offset-3"
            ><input v-model="gender" type="radio" name="gender" :value="option.value" class="sr-only">{{ option.label }}</label>
          </div>
          <FieldError v-if="form.errors.gender" :message="form.errors.gender" />
        </fieldset>
        <FormMessage :message="form.message" />
        <p role="status" class="font-semibold">{{ notice }}</p>
        <div class="flex flex-wrap gap-2.5">
          <button type="submit" class="btn btn-ink" :disabled="form.blocked">{{ form.pending ? 'Kaydediliyor' : 'Kaydet' }}</button>
          <button type="button" class="btn btn-line" @click="edit(actor)">Geri al</button>
          <button v-if="actor" type="button" class="btn btn-line" @click="confirming = true">Oyuncuyu sil</button>
        </div>
      </form>
      <ConfirmDialog v-model:open="confirming" title="Oyuncu silinsin mi?" action="Oyuncuyu sil" :pending="removal.pending" :error="removal.message" @confirm="remove">
        <p><strong>{{ actor?.name }}</strong> silinir. Bir filmde oynuyorsa önce o filmden çıkarman gerekir.</p>
      </ConfirmDialog>
    </template>
  </AdminWorkspace>
</template>
