<script setup lang="ts">
import type { Actor, MovieCard, MovieDetail } from '#shared/types/api'
import { names, yearOf } from '~/utils/format'

definePageMeta({ layout: 'panel', middleware: 'admin' })
const { t } = useI18n()
const { formatCount, formatRating } = useFormat()
useSeoMeta({ title: () => t('admin.pageTitle', { section: t('admin.movies') }), robots: 'noindex' })

const api = useApi()
const route = useRoute()
const { q, page, error, data: movies, refresh, goTo } = await useAdminList('admin-movies', query => api.movies.list(query))
const { data: terms } = await usePageData('admin-movie-terms', async () => {
  const [genres, languages] = await Promise.all([api.genres.list(), api.languages.list()])
  return { genres, languages }
})

interface Draft {
  title: string
  description: string
  releaseDate: string
  rating: string
  trailerUrl: string
  genreIds: string[]
  languageIds: string[]
  actors: Actor[]
}
const empty = (): Draft => ({ title: '', description: '', releaseDate: '', rating: '', trailerUrl: '', genreIds: [], languageIds: [], actors: [] })
const draftOf = (movie: MovieDetail): Draft => ({
  title: movie.title,
  description: movie.description,
  releaseDate: movie.releaseDate,
  rating: formatRating(movie.rating),
  trailerUrl: movie.trailerUrl ?? '',
  genreIds: movie.genres.map(genre => genre.id),
  languageIds: movie.languages.map(language => language.id),
  actors: [...movie.actors],
})

const workspace = useTemplateRef('workspace')
const editing = ref(false)
const movie = ref<MovieDetail | null>(null)
const draft = ref(empty())
const image = ref<File | null>(null)
const { notice, notify, clearNotice } = useNotice()
const confirming = ref(false)
const form = reactive(useForm())
const removal = reactive(useForm())
const opening = reactive(useForm())

function edit(target: MovieDetail | null) {
  movie.value = target
  draft.value = target ? draftOf(target) : empty()
  image.value = null
  form.errors = {}
  form.message = ''
  editing.value = true
}

function create() {
  clearNotice()
  edit(null)
  workspace.value?.focusEditor()
}

async function open(card: MovieCard) {
  clearNotice()
  const detail = await opening.submit(() => api.movies.get(card.id))
  if (detail) {
    edit(detail)
    workspace.value?.focusEditor()
  }
}

async function save() {
  clearNotice()
  const { actors, rating, trailerUrl, ...rest } = draft.value
  const input = {
    ...rest,
    // A rating that is not a number is sent empty; the backend answers with the error of the field.
    rating: rating.trim() && Number.isFinite(Number(rating.replace(',', '.'))) ? Number(rating.replace(',', '.')) : null,
    trailerUrl: trailerUrl.trim() || null,
    actorIds: actors.map(actor => actor.id),
  }
  const current = movie.value
  const saved = await form.submit(() => current ? api.movies.update(current.id, input, image.value) : api.movies.create(input, image.value))
  if (saved) {
    edit(saved)
    notify(() => t(current ? 'common.itemSaved' : 'common.itemAdded', { name: saved.title }))
    await refresh()
  }
}

async function remove() {
  const target = movie.value
  const done = target && await removal.submit(async () => {
    await api.movies.remove(target.id)
    return true
  })
  if (done) {
    confirming.value = false
    editing.value = false
    movie.value = null
    notify(() => t('common.itemDeleted', { name: target.title }))
    await refresh()
  }
}

function revert() {
  clearNotice()
  edit(movie.value)
}

onMounted(() => {
  if (route.query.new) {
    create()
  }
})
</script>

<template>
  <AdminWorkspace
    ref="workspace" :title="t('admin.movies')" :editing="editing" :editor-label="movie ? t('adminMovies.edit') : t('adminMovies.add')" :theme="movie?.theme"
    @close="editing = false"
  >
    <template #actions>
      <label for="movie-filter" class="sr-only">{{ t('adminMovies.filter') }}</label>
      <input id="movie-filter" v-model="q" type="search" :placeholder="t('adminMovies.filter')" maxlength="100" class="field w-full! sm:w-56!">
      <button type="button" class="btn btn-danger min-h-12!" @click="create">{{ t('adminMovies.add') }}</button>
    </template>

    <FormMessage :message="error || opening.message" />
    <table v-if="movies.items.length" class="table">
      <thead>
        <tr>
          <th scope="col">{{ t('adminMovies.title') }}</th><th scope="col" class="max-sm:hidden">{{ t('adminMovies.genre') }}</th>
          <th scope="col" class="text-right!">{{ t('adminMovies.year') }}</th><th scope="col" class="text-right!">{{ t('adminMovies.imdb') }}</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="item in movies.items" :key="item.id" :class="editing && item.id === movie?.id && 'bg-selected'">
          <th scope="row">
            <button type="button" class="flex w-full items-center gap-3.5 text-left font-bold hover:underline" :aria-pressed="editing && item.id === movie?.id" @click="open(item)">
              <span class="h-18 w-12 flex-none overflow-hidden rounded-md bg-line text-[0px]"><PosterImage :src="item.posterThumbUrl" :title="item.title" /></span>
              <span class="min-w-0 wrap-anywhere">{{ item.title }}</span>
            </button>
          </th>
          <td class="max-sm:hidden">{{ names(item.genres) }}</td>
          <td class="text-right!">{{ yearOf(item.releaseDate) }}</td>
          <td class="text-right! font-bold">{{ formatRating(item.rating) }}</td>
        </tr>
      </tbody>
    </table>
    <p role="status" class="mt-4">
      {{ (!editing && notice) || (movies.totalItems ? t('adminMovies.hint', { count: formatCount(movies.totalItems) }, movies.totalItems) : q ? t('adminMovies.noMatch') : t('adminMovies.none')) }}
    </p>
    <PagerNav :page="page" :total-pages="movies.totalPages" @change="goTo" />

    <template #editor>
      <form class="grid gap-4" method="post" novalidate @submit.prevent="save">
        <h2 class="display text-5xl leading-none wrap-anywhere">{{ movie?.title ?? t('adminMovies.new') }}</h2>
        <ImageInput v-model="image" :label="movie ? t('adminMovies.changePoster') : t('adminMovies.choosePoster')" :current-url="movie?.posterUrl ?? null" shape="aspect-2/3" :error="form.errors.image" />
        <p class="max-w-[38ch]">
          {{ image || !movie ? t('adminMovies.colorsPending') : t('adminMovies.colorsReady') }}
        </p>
        <FormField v-model="draft.title" :label="t('adminMovies.fieldTitle')" maxlength="200" required :error="form.errors.title" />
        <FormField v-model="draft.description" :label="t('adminMovies.fieldDescription')" multiline rows="5" maxlength="5000" required :error="form.errors.description" />
        <div class="grid grid-cols-2 gap-4">
          <FormField v-model="draft.releaseDate" :label="t('adminMovies.fieldReleased')" type="date" required :error="form.errors.releaseDate" />
          <FormField v-model="draft.rating" :label="t('adminMovies.fieldRating')" inputmode="decimal" placeholder="0-10" required :error="form.errors.rating" />
        </div>
        <FormField v-model="draft.trailerUrl" :label="t('adminMovies.fieldTrailer')" type="url" placeholder="https://" :error="form.errors.trailerUrl" />
        <TermPicker v-model="draft.genreIds" :legend="t('admin.genres')" :terms="terms.genres" :empty-text="t('adminMovies.genresEmpty')" :error="form.errors.genreIds" />
        <TermPicker v-model="draft.languageIds" :legend="t('admin.languages')" :terms="terms.languages" :empty-text="t('adminMovies.languagesEmpty')" :error="form.errors.languageIds" />
        <ActorPicker v-model="draft.actors" :error="form.errors.actorIds" />
        <FormMessage :message="form.message" />
        <p role="status" class="font-semibold">{{ notice }}</p>
        <div class="flex flex-wrap gap-2.5">
          <button type="submit" class="btn btn-ink" :disabled="form.blocked">{{ form.pending ? t('common.saving') : t('common.save') }}</button>
          <button type="button" class="btn btn-line" @click="revert">{{ t('common.revert') }}</button>
          <button v-if="movie" type="button" class="btn btn-line" @click="confirming = true">{{ t('adminMovies.delete') }}</button>
        </div>
        <NuxtLink v-if="movie" :to="`/movies/${movie.id}`" class="inline-flex min-h-11 items-center font-semibold underline underline-offset-3">{{ t('adminMovies.openPage') }}</NuxtLink>
      </form>
      <ConfirmDialog v-model:open="confirming" :title="t('adminMovies.confirmTitle')" :action="t('adminMovies.delete')" :pending="removal.pending" :error="removal.message" @confirm="remove">
        <p>{{ t('adminMovies.confirmText', { title: movie?.title ?? '' }) }}</p>
      </ConfirmDialog>
    </template>
  </AdminWorkspace>
</template>
