<script setup lang="ts">
import type { MovieSort } from '#shared/types/api'
import { formatCount } from '~/utils/format'
import { queryId, queryPage, queryText } from '~/utils/query'

const PAGE_SIZE = 30
/** Adresteki Türkçe değerler -> backend sıralaması */
const SORTS: { value: string, label: string, sort: MovieSort }[] = [
  { value: 'yeni', label: 'Son eklenen', sort: 'newest' },
  { value: 'tarih', label: 'Yayın tarihi', sort: 'release' },
  { value: 'puan', label: 'IMDb puanı', sort: 'rating' },
  { value: 'ad', label: 'Ada göre', sort: 'title' },
]

const api = useApi()
const route = useRoute()

const filters = computed(() => ({
  q: queryText(route.query.ara),
  genreId: queryId(route.query.tur),
  sort: SORTS.find(item => item.value === route.query.sirala) ?? SORTS[0]!,
  page: queryPage(route.query.sayfa),
}))

/** Süzgeç değişince ilk sayfaya dönülür; varsayılan değerler adrese yazılmaz. */
function link(change: { ara?: string, tur?: string, sirala?: string, sayfa?: number }) {
  const { q, genreId, sort } = filters.value
  const next = { ara: q, tur: genreId, sirala: sort.value, sayfa: 0, ...change }
  return {
    path: '/filmler',
    query: {
      ...(next.ara && { ara: next.ara }),
      ...(next.tur && { tur: next.tur }),
      ...(next.sirala !== SORTS[0]!.value && { sirala: next.sirala }),
      ...(next.sayfa > 0 && { sayfa: String(next.sayfa + 1) }),
    },
  }
}

const { data, refresh, failure } = await usePageData('movie-list', async () => {
  const { q, genreId, sort, page } = filters.value
  const [movies, genres] = await Promise.all([
    api.movies.list({ q, genreId, sort: sort.sort, page, size: PAGE_SIZE }), api.genres.list(),
  ])
  return { movies, genres }
})
watch(filters, async (now, before) => {
  await refresh()
  if (now.page !== before.page) {
    window.scrollTo({ top: 0 })
  }
})

async function sortBy(sirala: string) {
  await navigateTo(link({ sirala }))
  // Yenilenemeyen listede aynı sıralama yeniden seçilirse adres değişmez; yine de denenmeli.
  if (failure.value) {
    await refresh()
  }
}

const genreName = computed(() => data.value.genres.find(genre => genre.id === filters.value.genreId)?.name)
const summary = computed(() => {
  const { totalItems } = data.value.movies
  const scope = [filters.value.q && `“${filters.value.q}” aramasında`, genreName.value && `${genreName.value} türünde`].filter(Boolean).join(', ')
  const count = totalItems ? `${formatCount(totalItems)} film` : 'film yok'
  return scope ? `${scope} ${count}` : totalItems ? count : 'Katalogda henüz film yok.'
})

useSeoMeta({
  title: () => (genreName.value ? `${genreName.value} filmleri` : 'Tüm filmler'),
  description: 'Bütün filmler; türe göre süz, tarihe, puana ya da ada göre sırala.',
  ogTitle: 'Tüm filmler',
})
</script>

<template>
  <div>
    <PageBand title="Filmler">
      <nav aria-label="Türe göre süz" class="mt-7 flex flex-wrap md:-ml-4 gap-1.5">
        <NuxtLink :to="link({ tur: '' })" class="chip" :class="!filters.genreId && 'chip-on'" :aria-current="!filters.genreId ? 'true' : undefined">Hepsi</NuxtLink>
        <NuxtLink
          v-for="genre in data.genres" :key="genre.id" :to="link({ tur: genre.id })" class="chip"
          :class="genre.id === filters.genreId && 'chip-on'" :aria-current="genre.id === filters.genreId ? 'true' : undefined"
        >{{ genre.name }}</NuxtLink>
      </nav>
    </PageBand>

    <div class="gutter py-8">
      <div class="mb-7 flex flex-wrap items-center gap-x-4 gap-y-3">
        <p role="status" class="mr-auto min-w-0 wrap-anywhere font-semibold first-letter:uppercase">{{ failure || summary }}</p>
        <button v-if="failure" type="button" class="btn btn-sm btn-ink" @click="refresh">Tekrar dene</button>
        <NuxtLink v-if="filters.q" :to="link({ ara: '' })" class="btn btn-sm btn-line">Aramayı temizle</NuxtLink>
        <label class="flex items-center gap-2.5 font-semibold">Sırala
          <select class="field w-auto!" :value="filters.sort.value" @change="sortBy(($event.target as HTMLSelectElement).value)">
            <option v-for="sort in SORTS" :key="sort.value" :value="sort.value">{{ sort.label }}</option>
          </select>
        </label>
      </div>
      <ul v-if="data.movies.items.length" class="poster-grid">
        <li v-for="movie in data.movies.items" :key="movie.id"><MovieTile :movie="movie" /></li>
      </ul>
      <PagerNav :page="filters.page" :total-pages="data.movies.totalPages" :to="page => link({ sayfa: page })" />
    </div>
  </div>
</template>
