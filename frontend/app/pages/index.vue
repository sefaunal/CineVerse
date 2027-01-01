<script setup lang="ts">
import type { MovieCard } from '#shared/types/api'
import { STAGE } from '~/utils/theme'

const RAIL_SIZE = 20

definePageMeta({ layout: 'stage' })

const api = useApi()
const { t, locale } = useI18n()
const messageOf = useErrorMessage()
// Coming back from a movie, the same movie and genre are still selected.
const genreId = useState<string | null>('stage-genre', () => null)
const selectedId = useState<string | null>('stage-movie', () => null)
const picked = useState<MovieCard | null>('stage-picked', () => null)
const genreEmpty = ref(false)
const failure = ref('')
const status = computed(() => failure.value || (genreEmpty.value ? t('home.genreEmpty') : ''))
watch(locale, () => { failure.value = '' })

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

usePageTheme(() => movie.value?.theme, STAGE)
useHead({ title: 'CineVerse', titleTemplate: null })
useSeoMeta({
  description: () => t('app.tagline'),
  ogTitle: 'CineVerse',
  ogDescription: () => t('app.tagline'),
  ogImage: useAbsoluteUrl(() => movie.value?.posterUrl),
})

let latest = 0
async function attempt(action: () => Promise<void>) {
  failure.value = ''
  genreEmpty.value = false
  try {
    await action()
  }
  catch (error) {
    failure.value = messageOf(error)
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
    genreEmpty.value = true
    return
  }
  data.value.movies = items
  genreId.value = id
  picked.value = keep
  // Keeps a selection made on the rail while the list was loading.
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
        <h1 class="sr-only">{{ t('home.heading') }}</h1>
        <HomeCards :movies="rail" :selected-id="movie.id" @select="selectedId = $event" @random="chooseRandom" />
      </div>
    </template>
  </div>
</template>
