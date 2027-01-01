<script setup lang="ts">
import type { Actor, MovieCard, MovieDetail } from '#shared/types/api'
import { formatCount, formatRating, names, yearOf } from '~/utils/format'

definePageMeta({ layout: 'panel', middleware: 'admin' })
useSeoMeta({ title: 'Filmler, yönetim', robots: 'noindex' })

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
  rating: String(movie.rating).replace('.', ','),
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
const notice = ref('')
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
  notice.value = ''
  edit(null)
  workspace.value?.focusEditor()
}

async function open(card: MovieCard) {
  notice.value = ''
  const detail = await opening.submit(() => api.movies.get(card.id))
  if (detail) {
    edit(detail)
    workspace.value?.focusEditor()
  }
}

async function save() {
  notice.value = ''
  const { actors, rating, trailerUrl, ...rest } = draft.value
  const input = {
    ...rest,
    // Sayıya çevrilemeyen puan boş gönderilir; backend alanın hatasını döner.
    rating: rating.trim() && Number.isFinite(Number(rating.replace(',', '.'))) ? Number(rating.replace(',', '.')) : null,
    trailerUrl: trailerUrl.trim() || null,
    actorIds: actors.map(actor => actor.id),
  }
  const current = movie.value
  const saved = await form.submit(() => current ? api.movies.update(current.id, input, image.value) : api.movies.create(input, image.value))
  if (saved) {
    edit(saved)
    notice.value = current ? `${saved.title} kaydedildi.` : `${saved.title} eklendi.`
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
    notice.value = `${target.title} silindi.`
    await refresh()
  }
}

function revert() {
  edit(movie.value)
  notice.value = 'Değişiklikler geri alındı.'
}

onMounted(() => {
  if (route.query.yeni) {
    create()
  }
})
</script>

<template>
  <AdminWorkspace
    ref="workspace" title="Filmler" :editing="editing" :editor-label="movie ? 'Film düzenle' : 'Film ekle'" :theme="movie?.theme"
    @close="editing = false"
  >
    <template #actions>
      <label for="movie-filter" class="sr-only">Filmlerde ara</label>
      <input id="movie-filter" v-model="q" type="search" placeholder="Filmlerde ara" maxlength="100" class="field w-full! sm:w-56!">
      <button type="button" class="btn btn-danger min-h-12!" @click="create">Film ekle</button>
    </template>

    <FormMessage :message="error || opening.message" />
    <table v-if="movies.items.length" class="table">
      <thead>
        <tr>
          <th scope="col">Film</th><th scope="col" class="max-sm:hidden">Tür</th>
          <th scope="col" class="text-right!">Yıl</th><th scope="col" class="text-right!">IMDb</th>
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
      {{ (!editing && notice) || (movies.totalItems ? `${formatCount(movies.totalItems)} film. Düzenlemek için bir satır seç.` : q ? 'Eşleşen film yok.' : 'Henüz film yok. İlk filmi ekle.') }}
    </p>
    <PagerNav :page="page" :total-pages="movies.totalPages" @change="goTo" />

    <template #editor>
      <form class="grid gap-4" method="post" novalidate @submit.prevent="save">
        <h2 class="display text-5xl leading-none wrap-anywhere">{{ movie?.title ?? 'Yeni film' }}</h2>
        <ImageInput v-model="image" :label="movie ? 'Afişi değiştir' : 'Afiş seç'" :current-url="movie?.posterUrl ?? null" shape="aspect-2/3" :error="form.errors.image" />
        <p class="max-w-[38ch]">
          {{ image || !movie ? 'Kaydettiğinde sayfa rengi bu afişten alınacak.' : 'Sayfa rengi afişten alındı. Metinler bu renkte okunaklı.' }}
        </p>
        <FormField v-model="draft.title" label="Film adı" maxlength="200" required :error="form.errors.title" />
        <FormField v-model="draft.description" label="Açıklama" multiline rows="5" maxlength="5000" required :error="form.errors.description" />
        <div class="grid grid-cols-2 gap-4">
          <FormField v-model="draft.releaseDate" label="Yayın tarihi" type="date" required :error="form.errors.releaseDate" />
          <FormField v-model="draft.rating" label="IMDb puanı" inputmode="decimal" placeholder="0-10" required :error="form.errors.rating" />
        </div>
        <FormField v-model="draft.trailerUrl" label="Fragman adresi (isteğe bağlı)" type="url" placeholder="https://" :error="form.errors.trailerUrl" />
        <TermPicker v-model="draft.genreIds" legend="Türler" :terms="terms.genres" empty-text="Önce Türler bölümünden tür ekle." :error="form.errors.genreIds" />
        <TermPicker v-model="draft.languageIds" legend="Diller" :terms="terms.languages" empty-text="Önce Diller bölümünden dil ekle." :error="form.errors.languageIds" />
        <ActorPicker v-model="draft.actors" :error="form.errors.actorIds" />
        <FormMessage :message="form.message" />
        <p role="status" class="font-semibold">{{ notice }}</p>
        <div class="flex flex-wrap gap-2.5">
          <button type="submit" class="btn btn-ink" :disabled="form.blocked">{{ form.pending ? 'Kaydediliyor' : 'Kaydet' }}</button>
          <button type="button" class="btn btn-line" @click="revert">Geri al</button>
          <button v-if="movie" type="button" class="btn btn-line" @click="confirming = true">Filmi sil</button>
        </div>
        <NuxtLink v-if="movie" :to="`/filmler/${movie.id}`" class="inline-flex min-h-11 items-center font-semibold underline underline-offset-3">Film sayfasını aç</NuxtLink>
      </form>
      <ConfirmDialog v-model:open="confirming" title="Film silinsin mi?" action="Filmi sil" :pending="removal.pending" :error="removal.message" @confirm="remove">
        <p><strong>{{ movie?.title }}</strong> afişi ve yorumlarıyla birlikte silinir. Bu işlem geri alınamaz.</p>
      </ConfirmDialog>
    </template>
  </AdminWorkspace>
</template>
