<script setup lang="ts">
import type { MovieCard, Term } from '#shared/types/api'
import { scrollBehavior } from '~/utils/motion'
import { names, titleFit, yearOf } from '~/utils/format'

const { t } = useI18n()
const { formatRating } = useFormat()
const { movies, movie, genres, genreId } = defineProps<{
  movies: MovieCard[]
  movie: MovieCard
  genres: Term[]
  genreId: string | null
  status: string
}>()
const emit = defineEmits<{ select: [id: string], genre: [id: string | null], random: [] }>()
const { mark, nameFor } = useMorph()
const rail = useTemplateRef('rail')

const selectedIndex = computed(() => movies.findIndex(item => item.id === movie.id))
const facts = computed(() => [yearOf(movie.releaseDate), names(movie.genres), names(movie.languages)].filter(Boolean).join(', '))

/** Arrow keys move the selection; the whole rail is a single tab stop. */
function move(event: KeyboardEvent) {
  const last = movies.length - 1
  const current = Math.max(selectedIndex.value, 0)
  const target = { ArrowRight: Math.min(current + 1, last), ArrowLeft: Math.max(current - 1, 0), Home: 0, End: last }[event.key]
  const next = target === undefined ? undefined : movies[target]
  if (next) {
    event.preventDefault()
    emit('select', next.id)
    void nextTick(() => selectedButton()?.focus({ preventScroll: true }))
  }
}

const selectedButton = () => rail.value?.querySelector<HTMLElement>('[aria-pressed="true"]')

watch(() => movie.id, async () => {
  await nextTick()
  const button = selectedButton()
  if (rail.value && button) {
    rail.value.scrollTo({ left: button.offsetLeft - (rail.value.clientWidth - button.offsetWidth) / 2, behavior: scrollBehavior() })
  }
})
</script>

<template>
  <StageHero class="max-xl:pb-(--nav-h)">
    <template #poster>
      <Transition name="poster-swap">
        <NuxtLink
          :key="movie.id" :to="`/movies/${movie.id}`" :aria-label="t('home.openTitle', { title: movie.title })" tabindex="-1"
          class="absolute inset-0 block bg-bg" :style="nameFor(movie.id)" @click="mark(movie.id)"
        >
          <PosterImage :src="movie.posterUrl" :title="movie.title" eager />
        </NuxtLink>
      </Transition>
    </template>

    <div class="title-box gutter [--title-max:min(11vw,17.5svh,10.25rem)]">
      <h1 class="poster-title" :style="titleFit(movie.title)">{{ movie.title }}</h1>
      <p class="mt-5 font-semibold">{{ facts }}. {{ t('home.imdb', { rating: formatRating(movie.rating) }) }}</p>
      <p class="mt-2 line-clamp-3 max-w-[430px] text-lg">{{ movie.description }}</p>
      <div class="mt-6 flex flex-wrap gap-3">
        <NuxtLink :to="`/movies/${movie.id}`" class="btn btn-accent" @click="mark(movie.id)">{{ t('home.open') }}</NuxtLink>
        <button type="button" class="btn btn-line" @click="emit('random')">{{ t('home.random') }}</button>
      </div>
    </div>

    <div class="mt-[clamp(20px,4vh,44px)] pb-6">
      <div role="group" :aria-label="t('home.genreFilter')" class="rail gutter flex gap-1.5 py-1">
        <button type="button" class="chip" :class="!genreId && 'chip-on'" :aria-pressed="!genreId" @click="emit('genre', null)">{{ t('common.all') }}</button>
        <button
          v-for="genre in genres" :key="genre.id" type="button" class="chip" :class="genre.id === genreId && 'chip-on'"
          :aria-pressed="genre.id === genreId" @click="emit('genre', genre.id)"
        >{{ genre.name }}</button>
      </div>
      <p role="status" class="gutter" :class="status && 'pt-3 font-semibold'">{{ status }}</p>
      <div
        ref="rail" role="group" :aria-label="t('home.rail')" data-testid="movie-rail"
        class="rail gutter relative flex h-[218px] items-end gap-3 py-1.5" @keydown="move"
      >
        <button
          v-for="item in movies" :key="item.id" type="button" :aria-label="item.title" :aria-pressed="item.id === movie.id"
          :tabindex="item.id === movie.id ? 0 : -1"
          class="flex-none overflow-hidden rounded-[10px] transition-[width,height] duration-450 ease-glide"
          :class="item.id === movie.id ? 'h-[204px] w-[136px] shadow-[0_0_0_4px_var(--ink)]' : 'h-[156px] w-[104px]'"
          @click="emit('select', item.id)"
        >
          <PosterImage :src="item.posterThumbUrl" :title="item.title" />
        </button>
        <NuxtLink to="/movies" class="flex h-[156px] w-[104px] flex-none items-end rounded-[10px] border-2 border-current p-2.5 leading-tight font-bold">
          {{ t('home.allMovies') }}
        </NuxtLink>
      </div>
    </div>
  </StageHero>
</template>
