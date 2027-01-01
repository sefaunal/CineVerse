<script setup lang="ts">
import type { MovieSort } from '#shared/types/api'
import { queryId, queryPage, queryText } from '~/utils/query'

const PAGE_SIZE = 30
const SORTS = [
  { value: 'newest', label: 'movies.sortNewest' },
  { value: 'release', label: 'movies.sortRelease' },
  { value: 'rating', label: 'movies.sortRating' },
  { value: 'title', label: 'movies.sortTitle' },
] as const satisfies { value: MovieSort, label: string }[]

const { t } = useI18n()
const { formatCount } = useFormat()
const api = useApi()
const route = useRoute()

const filters = computed(() => ({
  q: queryText(route.query.q),
  genreId: queryId(route.query.genre),
  sort: SORTS.find(item => item.value === route.query.sort)?.value ?? SORTS[0].value,
  page: queryPage(route.query.page),
}))

/** Changing a filter returns to the first page; default values stay out of the address. */
function link(change: { q?: string, genre?: string, sort?: string, page?: number }) {
  const { q, genreId, sort } = filters.value
  const next = { q, genre: genreId, sort: sort as string, page: 0, ...change }
  return {
    path: '/movies',
    query: {
      ...(next.q && { q: next.q }),
      ...(next.genre && { genre: next.genre }),
      ...(next.sort !== SORTS[0].value && { sort: next.sort }),
      ...(next.page > 0 && { page: String(next.page + 1) }),
    },
  }
}

const { data, refresh, failure } = await usePageData('movie-list', async () => {
  const { q, genreId, sort, page } = filters.value
  const [movies, genres] = await Promise.all([
    api.movies.list({ q, genreId, sort, page, size: PAGE_SIZE }), api.genres.list(),
  ])
  return { movies, genres }
})
watch(filters, async (now, before) => {
  await refresh()
  if (now.page !== before.page) {
    window.scrollTo({ top: 0 })
  }
})

async function sortBy(sort: string) {
  await navigateTo(link({ sort }))
  // Choosing the same order again after a failed refresh leaves the address as it is, but should still retry.
  if (failure.value) {
    await refresh()
  }
}

const genreName = computed(() => data.value.genres.find(genre => genre.id === filters.value.genreId)?.name)
const summary = computed(() => {
  const { totalItems } = data.value.movies
  const { q } = filters.value
  if (!totalItems && !q && !genreName.value) {
    return t('movies.empty')
  }
  let text = t('movies.count', { count: formatCount(totalItems) }, totalItems)
  if (genreName.value) {
    text = t('movies.countIn', { count: text, genre: genreName.value })
  }
  return q ? t('movies.countFor', { count: text, query: q }) : text
})

useSeoMeta({
  title: () => (genreName.value ? t('movies.genreTitle', { genre: genreName.value }) : t('movies.allTitle')),
  description: () => t('movies.description'),
  ogTitle: () => t('movies.allTitle'),
})
</script>

<template>
  <div>
    <PageBand :title="t('movies.heading')">
      <nav :aria-label="t('movies.genreFilter')" class="mt-7 flex flex-wrap md:-ml-4 gap-1.5">
        <NuxtLink :to="link({ genre: '' })" class="chip" :class="!filters.genreId && 'chip-on'" :aria-current="!filters.genreId ? 'true' : undefined">{{ t('common.all') }}</NuxtLink>
        <NuxtLink
          v-for="genre in data.genres" :key="genre.id" :to="link({ genre: genre.id })" class="chip"
          :class="genre.id === filters.genreId && 'chip-on'" :aria-current="genre.id === filters.genreId ? 'true' : undefined"
        >{{ genre.name }}</NuxtLink>
      </nav>
    </PageBand>

    <div class="gutter py-8">
      <div class="mb-7 flex flex-wrap items-center gap-x-4 gap-y-3">
        <p role="status" class="mr-auto min-w-0 wrap-anywhere font-semibold first-letter:uppercase">{{ failure || summary }}</p>
        <button v-if="failure" type="button" class="btn btn-sm btn-ink" @click="refresh">{{ t('common.retry') }}</button>
        <NuxtLink v-if="filters.q" :to="link({ q: '' })" class="btn btn-sm btn-line">{{ t('movies.clearSearch') }}</NuxtLink>
        <label class="flex items-center gap-2.5 font-semibold">{{ t('movies.sort') }}
          <select class="field w-auto!" :value="filters.sort" @change="sortBy(($event.target as HTMLSelectElement).value)">
            <option v-for="sort in SORTS" :key="sort.value" :value="sort.value">{{ t(sort.label) }}</option>
          </select>
        </label>
      </div>
      <ul v-if="data.movies.items.length" class="poster-grid">
        <li v-for="movie in data.movies.items" :key="movie.id"><MovieTile :movie="movie" /></li>
      </ul>
      <PagerNav :page="filters.page" :total-pages="data.movies.totalPages" :to="page => link({ page })" />
    </div>
  </div>
</template>
