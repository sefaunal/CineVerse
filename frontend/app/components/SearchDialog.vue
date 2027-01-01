<script setup lang="ts">
import type { Actor, MovieCard } from '#shared/types/api'
import { searchKey } from '~/utils/format'

const { t, locale } = useI18n()
const { formatCount } = useFormat()
const messageOf = useErrorMessage()
const DEBOUNCE_MS = 250
const open = useSearchOpen()
const api = useApi()
const route = useRoute()
const dialog = useTemplateRef('dialog')
const input = useTemplateRef('input')

const q = ref('')
const movies = ref<MovieCard[]>([])
const actors = ref<Actor[]>([])
const total = ref(0)
const actorTotal = ref(0)
const failure = ref('')
const searched = ref<string | null>(null)
let timer: ReturnType<typeof setTimeout> | undefined
let latest = 0

const status = computed(() => {
  if (failure.value || searched.value === null) {
    return failure.value
  }
  if (!searched.value) {
    return total.value ? t('search.latest') : t('search.catalogueEmpty')
  }
  const foundMovies = total.value && t('search.movies', { count: formatCount(total.value) }, total.value)
  const foundActors = actorTotal.value && t('search.actors', { count: formatCount(actorTotal.value) }, actorTotal.value)
  if (!foundMovies && !foundActors) {
    return t('search.nothing')
  }
  const items = foundMovies && foundActors ? t('search.both', { movies: foundMovies, actors: foundActors }) : foundMovies || foundActors
  return t('search.found', { items })
})

async function search() {
  const ticket = ++latest
  const text = q.value.trim()
  try {
    const [foundMovies, foundActors] = await Promise.all([
      api.movies.list({ q: text, size: 24 }),
      text ? api.actors.list({ q: text, size: 12 }) : undefined,
    ])
    // A slow, older answer must not replace the results of what was typed later.
    if (ticket === latest) {
      movies.value = foundMovies.items
      total.value = foundMovies.totalItems
      actors.value = foundActors?.items ?? []
      actorTotal.value = foundActors?.totalItems ?? 0
      searched.value = text
      failure.value = ''
    }
  }
  catch (error) {
    if (ticket === latest) {
      movies.value = []
      actors.value = []
      failure.value = messageOf(error)
    }
  }
}

/** Why a movie is in the results, said openly unless its title matches. */
function reasonFor(movie: MovieCard): string | undefined {
  const key = searchKey(q.value)
  if (!key || searchKey(movie.title).includes(key)) {
    return undefined
  }
  const genre = movie.genres.find(item => searchKey(item.name).includes(key))
  if (genre) {
    return t('search.byGenre', { name: genre.name })
  }
  return actors.value.length === 1 ? t('search.byActor', { name: actors.value[0]!.name }) : t('search.byCast')
}

watch(q, () => {
  clearTimeout(timer)
  timer = setTimeout(search, DEBOUNCE_MS)
})

const { onClose } = useModal(dialog, open)
watch(open, async (value) => {
  if (value) {
    input.value?.focus()
    clearTimeout(timer)
    await search()
  }
  else {
    clearTimeout(timer)
    q.value = ''
  }
}, { flush: 'post' })

watch(locale, () => failure.value && search())
watch(() => route.fullPath, () => { open.value = false })

function onShortcut(event: KeyboardEvent) {
  const typing = (event.target as HTMLElement | null)?.closest?.('input, textarea, select, [contenteditable]')
  const slash = event.key === '/' && !event.ctrlKey && !event.metaKey && !event.altKey && !typing
  const commandK = event.key.toLowerCase() === 'k' && (event.ctrlKey || event.metaKey) && !event.altKey && !event.shiftKey
  // Search never opens on top of another dialog.
  if ((slash || commandK) && !document.querySelector('dialog[open]')) {
    event.preventDefault()
    open.value = true
  }
}

/** In a filled search box browsers only clear the text on Esc; here it always closes the dialog. */
const close = () => { open.value = false }

/** showModal disables the page behind, but Tab can still leave for the browser bar; this joins the two ends. */
function trapFocus(event: KeyboardEvent) {
  const items = [...dialog.value!.querySelectorAll<HTMLElement>('input, button, a[href]')]
  const [first, last] = [items[0], items.at(-1)]
  if (event.shiftKey && document.activeElement === first) {
    event.preventDefault()
    last?.focus()
  }
  else if (!event.shiftKey && document.activeElement === last) {
    event.preventDefault()
    first?.focus()
  }
}

onMounted(() => window.addEventListener('keydown', onShortcut))
onBeforeUnmount(() => {
  window.removeEventListener('keydown', onShortcut)
  clearTimeout(timer)
})
</script>

<template>
  <dialog
    ref="dialog" :aria-label="t('search.title')" class="m-0 h-dvh w-full overflow-y-auto bg-bg p-[clamp(20px,5vw,72px)] text-ink"
    @close="onClose" @keydown.tab="trapFocus" @keydown.esc.prevent="close"
  >
    <div v-if="open" class="mx-auto max-w-[1100px]">
      <div class="flex items-center gap-4 border-b-4 border-current">
        <label for="search-q" class="sr-only">{{ t('search.label') }}</label>
        <input
          id="search-q" ref="input" v-model="q" type="search" :placeholder="t('search.placeholder')" autocomplete="off" maxlength="100"
          enterkeyhint="search"
          class="display h-[clamp(72px,12vw,110px)] min-w-0 flex-1 appearance-none bg-transparent text-[clamp(2.25rem,7vw,5.75rem)] leading-none outline-none placeholder:text-current placeholder:opacity-60 [&::-webkit-search-cancel-button]:hidden"
        >
        <button type="button" class="btn btn-sm btn-line" @click="open = false">{{ t('common.close') }}</button>
      </div>
      <p aria-live="polite" class="my-5 font-semibold">{{ status }}</p>

      <section v-if="actors.length" :aria-label="t('nav.actors')" class="mb-9">
        <ul class="flex flex-wrap gap-2.5">
          <li v-for="actor in actors" :key="actor.id">
            <NuxtLink :to="`/actors/${actor.id}`" class="btn btn-sm btn-line pl-1.5!">
              <ActorPhoto :actor="actor" class="size-8 rounded-full" />{{ actor.name }}
            </NuxtLink>
          </li>
        </ul>
      </section>

      <section v-if="movies.length" :aria-label="t('nav.movies')">
        <ul class="poster-grid">
          <li v-for="movie in movies" :key="movie.id"><MovieTile :movie="movie" :note="reasonFor(movie)" /></li>
        </ul>
        <NuxtLink v-if="total > movies.length" :to="{ path: '/movies', query: q.trim() ? { q: q.trim() } : {} }" class="btn btn-ink mt-10">
          {{ t('search.showAll', { count: formatCount(total) }) }}
        </NuxtLink>
      </section>
    </div>
  </dialog>
</template>
