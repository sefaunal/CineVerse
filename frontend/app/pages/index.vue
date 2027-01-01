<script setup lang="ts">
import type { MovieCard } from '#shared/types/api'
import { messageOf } from '~/utils/apiError'
import { NIGHT } from '~/utils/theme'

const RAIL_SIZE = 20

definePageMeta({ layout: 'stage' })

const api = useApi()
// Filmden geri dönünce aynı film ve aynı tür seçili kalsın.
const genreId = useState<string | null>('stage-genre', () => null)
const selectedId = useState<string | null>('stage-movie', () => null)
const picked = useState<MovieCard | null>('stage-picked', () => null)
const status = ref('')

const load = (genre: string | null) => api.movies.list({ size: RAIL_SIZE, genreId: genre ?? undefined })
const { data } = await usePageData('home', async () => {
  const [movies, genres] = await Promise.all([load(genreId.value), api.genres.list()])
  return { movies: movies.items, genres }
})

const rail = computed(() => {
  const { movies } = data.value
  return picked.value && !movies.some(movie => movie.id === picked.value?.id) ? [picked.value, ...movies] : movies
})
const movie = computed(() => rail.value.find(item => item.id === selectedId.value) ?? rail.value[0])

usePageTheme(() => movie.value?.theme, NIGHT)
useHead({ title: 'CineVerse', titleTemplate: null })
useSeoMeta({
  description: 'Filmleri kendi renkleriyle keşfet, oyuncularına bak, yorumunu paylaş.',
  ogTitle: 'CineVerse',
  ogDescription: 'Filmleri kendi renkleriyle keşfet, oyuncularına bak, yorumunu paylaş.',
  ogImage: useAbsoluteUrl(() => movie.value?.posterUrl),
})

let latest = 0
async function attempt(action: () => Promise<void>) {
  status.value = ''
  try {
    await action()
  }
  catch (error) {
    status.value = messageOf(error)
  }
}

async function showGenre(id: string | null, keep: MovieCard | null = null) {
  const ticket = ++latest
  const selectedBefore = selectedId.value
  const { items } = await load(id)
  if (ticket !== latest) {
    return
  }
  if (!items.length && !keep) {
    status.value = 'Bu türde henüz film yok.'
    return
  }
  data.value.movies = items
  genreId.value = id
  picked.value = keep
  // Liste beklenirken rafta gezinildiyse o seçim korunur.
  const movedTo = selectedId.value !== selectedBefore && items.find(item => item.id === selectedId.value)
  selectedId.value = (keep ?? (movedTo || items[0]))?.id ?? null
}

const chooseGenre = (id: string | null) => attempt(() => showGenre(id))

const chooseRandom = () => attempt(async () => {
  const random = await api.movies.random(movie.value?.id)
  if (genreId.value) {
    await showGenre(null, random)
  }
  else {
    picked.value = random
    selectedId.value = random.id
  }
})
</script>

<template>
  <div>
    <HomeEmpty v-if="!movie" />
    <template v-else>
      <HomeStage
        class="max-md:hidden" :movies="rail" :movie="movie" :genres="data.genres" :genre-id="genreId" :status="status"
        @select="selectedId = $event" @genre="chooseGenre" @random="chooseRandom"
      />
      <div class="md:hidden">
        <h1 class="sr-only">Filmler</h1>
        <HomeCards :movies="rail" :selected-id="movie.id" @select="selectedId = $event" @random="chooseRandom" />
      </div>
    </template>
  </div>
</template>
