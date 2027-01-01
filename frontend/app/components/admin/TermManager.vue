<script setup lang="ts">
import type { Term } from '#shared/types/api'
import { formatCount, searchKey } from '~/utils/format'

/** Türler ve diller aynı ekranı kullanır. */
const { kind, noun } = defineProps<{ kind: 'genres' | 'languages', title: string, noun: string }>()
const api = useApi()[kind]
const { data: terms, refresh, failure } = await usePageData(`admin-${kind}`, () => api.list())

const q = ref('')
const shown = computed(() => terms.value.filter(term => searchKey(term.name).includes(searchKey(q.value))))
const newName = ref('')
const editingId = ref<string | null>(null)
const editedName = ref('')
const doomed = ref<Term | null>(null)
const confirming = computed({ get: () => doomed.value !== null, set: (open) => { if (!open) doomed.value = null } })
const notice = ref('')
const creation = reactive(useForm())
const renaming = reactive(useForm())
const removal = reactive(useForm())

async function create() {
  notice.value = ''
  const created = await creation.submit(() => api.create(newName.value))
  if (created) {
    newName.value = ''
    notice.value = `${created.name} eklendi.`
    await refresh()
  }
}

function startEdit(term: Term) {
  renaming.errors = {}
  renaming.message = ''
  editingId.value = term.id
  editedName.value = term.name
  void nextTick(() => document.getElementById(`edit-${term.id}`)?.focus())
}

async function rename(term: Term) {
  notice.value = ''
  const renamed = await renaming.submit(() => api.rename(term.id, editedName.value))
  if (renamed) {
    editingId.value = null
    notice.value = `${renamed.name} kaydedildi.`
    await refresh()
  }
}

async function remove() {
  const target = doomed.value
  const done = target && await removal.submit(async () => {
    await api.remove(target.id)
    return true
  })
  if (done) {
    doomed.value = null
    notice.value = `${target.name} silindi.`
    await refresh()
  }
}

function askRemoval(term: Term) {
  removal.message = ''
  doomed.value = term
}
</script>

<template>
  <main class="max-w-3xl px-[clamp(16px,3vw,40px)] py-8">
    <h1 class="display mb-6 text-[56px] leading-none">{{ title }}</h1>
    <form class="mb-8 flex flex-wrap items-end gap-3" method="post" novalidate @submit.prevent="create">
      <FormField v-model="newName" :label="`Yeni ${noun}`" maxlength="75" class="sm:w-72" :error="creation.errors.name" />
      <button type="submit" class="btn btn-danger min-h-12!" :class="creation.errors.name && 'self-start sm:mt-7'" :disabled="creation.blocked">Ekle</button>
    </form>
    <FormMessage :message="Object.keys(creation.errors).length ? '' : creation.message" />

    <div v-if="terms.length > 10" class="mb-3">
      <label for="term-filter" class="sr-only">{{ title }} içinde ara</label>
      <input id="term-filter" v-model="q" type="search" placeholder="Listede ara" class="field sm:w-72!">
    </div>
    <ul class="border-t border-line">
      <li v-for="term in shown" :key="term.id" class="border-b border-line py-2.5">
        <form v-if="editingId === term.id" class="flex flex-wrap items-center gap-2" method="post" novalidate @submit.prevent="rename(term)" @keydown.esc="editingId = null">
          <label :for="`edit-${term.id}`" class="sr-only">{{ term.name }} için yeni ad</label>
          <input :id="`edit-${term.id}`" v-model="editedName" maxlength="75" class="field w-auto! min-w-0 flex-1" :aria-invalid="renaming.message ? 'true' : undefined">
          <button type="submit" class="btn btn-sm btn-ink" :disabled="renaming.pending">Kaydet</button>
          <button type="button" class="btn btn-sm btn-line" @click="editingId = null">Vazgeç</button>
          <p v-if="renaming.message" role="alert" class="w-full font-semibold text-danger">{{ renaming.errors.name ?? renaming.message }}</p>
        </form>
        <div v-else class="flex items-center gap-2">
          <span class="min-w-0 flex-1 text-lg font-bold wrap-anywhere">{{ term.name }}</span>
          <button type="button" class="min-h-11 px-3 font-semibold underline underline-offset-3" :aria-label="`Düzenle: ${term.name}`" @click="startEdit(term)">Düzenle</button>
          <button type="button" class="min-h-11 px-3 font-semibold text-danger underline underline-offset-3" :aria-label="`${term.name} sil`" @click="askRemoval(term)">Sil</button>
        </div>
      </li>
    </ul>
    <p role="status" class="mt-4">{{ failure || notice || (terms.length ? `${formatCount(terms.length)} ${noun}` : `Henüz ${noun} yok.`) }}</p>

    <ConfirmDialog v-model:open="confirming" :title="`${doomed?.name ?? ''} silinsin mi?`" action="Sil" :pending="removal.pending" :error="removal.message" @confirm="remove">
      <p>Bir filmde kullanılıyorsa silinemez.</p>
    </ConfirmDialog>
  </main>
</template>
