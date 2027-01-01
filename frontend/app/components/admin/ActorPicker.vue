<script setup lang="ts">
import type { Actor } from '#shared/types/api'

const { t, locale } = useI18n()
const messageOf = useErrorMessage()
watch(locale, () => { failure.value = '' })
const DEBOUNCE_MS = 250
defineProps<{ error?: string }>()
const model = defineModel<Actor[]>({ required: true })
const api = useApi()
const id = useId()
const q = ref('')
const found = ref<Actor[]>([])
const nobody = ref(false)
const failure = ref('')
let timer: ReturnType<typeof setTimeout> | undefined
let latest = 0

const options = computed(() => found.value.filter(actor => !model.value.some(chosen => chosen.id === actor.id)))

watch(q, (value) => {
  clearTimeout(timer)
  const ticket = ++latest
  const text = value.trim()
  if (!text) {
    found.value = []
    nobody.value = false
    failure.value = ''
    return
  }
  timer = setTimeout(async () => {
    try {
      const { items } = await api.actors.list({ q: text, size: 8 })
      if (ticket === latest) {
        found.value = items
        nobody.value = !items.length
        failure.value = ''
      }
    }
    catch (error) {
      if (ticket === latest) {
        failure.value = messageOf(error)
      }
    }
  }, DEBOUNCE_MS)
})
onBeforeUnmount(() => clearTimeout(timer))

function add(actor: Actor) {
  model.value = [...model.value, actor]
  q.value = ''
  document.getElementById(id)?.focus()
}

/** Enter adds the first matching actor instead of saving the form. */
function addFirst() {
  const first = options.value[0]
  if (first) {
    add(first)
  }
}
</script>

<template>
  <div>
    <label :for="id" class="mb-1 block font-semibold">{{ t('admin.actors') }}</label>
    <ul v-if="model.length" class="mb-2 flex flex-wrap gap-2">
      <li v-for="actor in model" :key="actor.id">
        <button type="button" class="chip gap-2 bg-ink text-bg" :aria-label="t('adminActors.pickerRemove', { name: actor.name })" @click="model = model.filter(item => item.id !== actor.id)">
          {{ actor.name }}<span aria-hidden="true" class="text-xl leading-none">×</span>
        </button>
      </li>
    </ul>
    <input :id="id" v-model="q" type="search" autocomplete="off" :placeholder="t('adminActors.pickerPlaceholder')" maxlength="100" class="field" @keydown.enter.prevent="addFirst">
    <ul v-if="options.length" :aria-label="t('adminActors.pickerMatches')" class="mt-2 flex flex-wrap gap-2">
      <li v-for="actor in options" :key="actor.id">
        <button type="button" class="chip border-2 border-current" :aria-label="t('adminActors.pickerAdd', { name: actor.name })" @click="add(actor)">{{ actor.name }}</button>
      </li>
    </ul>
    <p role="status" class="mt-1">{{ failure || (nobody ? t('adminActors.pickerNone') : '') }}</p>
    <FieldError v-if="error" :message="error" />
  </div>
</template>
