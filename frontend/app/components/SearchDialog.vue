<script setup lang="ts">
import type { Actor, MovieCard } from '#shared/types/api'
import { messageOf } from '~/utils/apiError'
import { formatCount, searchKey } from '~/utils/format'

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
const status = ref('')
let timer: ReturnType<typeof setTimeout> | undefined
let latest = 0

function summary(text: string, movieCount: number, actorCount: number): string {
  if (!text) {
    return movieCount ? 'Son eklenen filmler' : 'Katalogda henüz film yok.'
  }
  if (!movieCount && !actorCount) {
    return 'Eşleşen sonuç yok. Bir oyuncu ya da tür adı dene.'
  }
  const parts = [movieCount && `${formatCount(movieCount)} film`, actorCount && `${formatCount(actorCount)} oyuncu`]
  return `${parts.filter(Boolean).join(' ve ')} bulundu`
}

async function search() {
  const ticket = ++latest
  const text = q.value.trim()
  try {
    const [foundMovies, foundActors] = await Promise.all([
      api.movies.list({ q: text, size: 24 }),
      text ? api.actors.list({ q: text, size: 12 }) : undefined,
    ])
    // Yavaş kalan eski bir yanıt, sonradan yazılanın sonucunu ezmesin.
    if (ticket === latest) {
      movies.value = foundMovies.items
      total.value = foundMovies.totalItems
      actors.value = foundActors?.items ?? []
      status.value = summary(text, foundMovies.totalItems, foundActors?.totalItems ?? 0)
    }
  }
  catch (error) {
    if (ticket === latest) {
      movies.value = []
      actors.value = []
      status.value = messageOf(error)
    }
  }
}

/** Sonucun neden geldiği: ad eşleşmesi dışında açıkça söylenir. */
function reasonFor(movie: MovieCard): string | undefined {
  const key = searchKey(q.value)
  if (!key || searchKey(movie.title).includes(key)) {
    return undefined
  }
  const genre = movie.genres.find(item => searchKey(item.name).includes(key))
  if (genre) {
    return `Tür: ${genre.name}`
  }
  return actors.value.length === 1 ? `Oyuncu: ${actors.value[0]!.name}` : 'Kadrosunda geçiyor'
}

watch(q, () => {
  clearTimeout(timer)
  timer = setTimeout(search, DEBOUNCE_MS)
})

watch(open, async (value) => {
  if (value) {
    dialog.value?.showModal()
    input.value?.focus()
    clearTimeout(timer)
    await search()
  }
  else {
    clearTimeout(timer)
    dialog.value?.close()
    q.value = ''
  }
}, { flush: 'post' })

watch(() => route.fullPath, () => { open.value = false })

function onShortcut(event: KeyboardEvent) {
  const typing = (event.target as HTMLElement | null)?.closest?.('input, textarea, select, [contenteditable]')
  const slash = event.key === '/' && !event.ctrlKey && !event.metaKey && !event.altKey && !typing
  const commandK = event.key.toLowerCase() === 'k' && (event.ctrlKey || event.metaKey) && !event.altKey && !event.shiftKey
  // Açık bir pencerenin üstüne arama açılmaz.
  if ((slash || commandK) && !document.querySelector('dialog[open]')) {
    event.preventDefault()
    open.value = true
  }
}

/** Dolu arama kutusunda Esc tarayıcıda yalnızca metni siler; burada her zaman pencereyi kapatır. */
const close = () => { open.value = false }

/** showModal arka planı etkisiz kılar ama Tab ile tarayıcı çubuğuna çıkılabilir; uçlar birbirine bağlanır. */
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
    ref="dialog" aria-label="Arama" class="m-0 h-dvh w-full overflow-y-auto bg-bg p-[clamp(20px,5vw,72px)] text-ink"
    @close="open = false" @keydown.tab="trapFocus" @keydown.esc.prevent="close"
  >
    <div v-if="open" class="mx-auto max-w-[1100px]">
      <div class="flex items-center gap-4 border-b-4 border-current">
        <label for="search-q" class="sr-only">Film, oyuncu veya tür</label>
        <input
          id="search-q" ref="input" v-model="q" type="search" placeholder="Ne arıyorsun?" autocomplete="off" maxlength="100"
          enterkeyhint="search"
          class="display h-[clamp(72px,12vw,110px)] min-w-0 flex-1 appearance-none bg-transparent text-[clamp(2.25rem,7vw,5.75rem)] leading-none outline-none placeholder:text-current placeholder:opacity-60 [&::-webkit-search-cancel-button]:hidden"
        >
        <button type="button" class="btn btn-sm btn-line" @click="open = false">Kapat</button>
      </div>
      <p aria-live="polite" class="my-5 font-semibold">{{ status }}</p>

      <section v-if="actors.length" aria-label="Oyuncular" class="mb-9">
        <ul class="flex flex-wrap gap-2.5">
          <li v-for="actor in actors" :key="actor.id">
            <NuxtLink :to="`/oyuncular/${actor.id}`" class="btn btn-sm btn-line pl-1.5!">
              <ActorPhoto :actor="actor" class="size-8 rounded-full" />{{ actor.name }}
            </NuxtLink>
          </li>
        </ul>
      </section>

      <section v-if="movies.length" aria-label="Filmler">
        <ul class="poster-grid">
          <li v-for="movie in movies" :key="movie.id"><MovieTile :movie="movie" :note="reasonFor(movie)" /></li>
        </ul>
        <NuxtLink v-if="total > movies.length" :to="{ path: '/filmler', query: q.trim() ? { ara: q.trim() } : {} }" class="btn btn-ink mt-10">
          Hepsini göster ({{ formatCount(total) }})
        </NuxtLink>
      </section>
    </div>
  </dialog>
</template>
