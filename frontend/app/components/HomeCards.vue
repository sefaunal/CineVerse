<script setup lang="ts">
import type { MovieCard } from '#shared/types/api'
import { names, titleFit, yearOf } from '~/utils/format'
import { scrollBehavior } from '~/utils/motion'
import { themeVars } from '~/utils/theme'

const { t } = useI18n()
const { formatRating } = useFormat()

/** Home page on phones: one movie per screen, swiped sideways. */
const { movies, selectedId } = defineProps<{ movies: MovieCard[], selectedId: string }>()
const emit = defineEmits<{ select: [id: string], random: [] }>()
const { mark, nameFor } = useMorph()
const track = useTemplateRef('track')
let observer: IntersectionObserver | undefined
let visibleId = ''

const selectedIndex = computed(() => movies.findIndex(movie => movie.id === selectedId))
/** The lazy loading of browsers also fetches posters several screens away, so distant cards wait with the small version. */
const posterFor = (movie: MovieCard, index: number) =>
  Math.abs(index - selectedIndex.value) <= 1 ? movie.posterUrl : movie.posterThumbUrl

function scrollToSelected(behavior: ScrollBehavior) {
  const card = track.value?.querySelector<HTMLElement>(`[data-id="${selectedId}"]`)
  if (track.value && card) {
    track.value.scrollTo({ left: card.offsetLeft, behavior })
  }
}

function observe() {
  observer?.disconnect()
  observer = new IntersectionObserver((entries) => {
    for (const entry of entries) {
      if (entry.isIntersecting) {
        visibleId = (entry.target as HTMLElement).dataset.id ?? ''
        emit('select', visibleId)
      }
    }
  }, { root: track.value, threshold: 0.6 })
  track.value?.querySelectorAll('[data-id]').forEach(card => observer?.observe(card))
}

onMounted(() => {
  scrollToSelected('instant')
  observe()
})
watch(() => movies, () => nextTick(observe))
// When the choice came from elsewhere than swiping (a random movie), go to that card.
watch(() => selectedId, (id) => {
  if (id !== visibleId) {
    void nextTick(() => scrollToSelected(scrollBehavior()))
  }
})
onBeforeUnmount(() => observer?.disconnect())
</script>

<template>
  <div
    ref="track" role="group" tabindex="0" :aria-label="t('home.cards')" data-testid="movie-cards"
    class="rail relative flex h-svh snap-x snap-mandatory overflow-y-hidden outline-none"
  >
    <section
      v-for="(movie, index) in movies" :key="movie.id" :data-id="movie.id" :aria-label="movie.title"
      class="palette flex h-full w-full flex-none snap-start flex-col bg-bg pb-(--nav-h) text-ink" :style="themeVars(movie.theme)"
    >
      <NuxtLink :to="`/movies/${movie.id}`" tabindex="-1" aria-hidden="true" class="block min-h-0 flex-1" :style="nameFor(movie.id)" @click="mark(movie.id)">
        <PosterImage :src="posterFor(movie, index)" :title="movie.title" :eager="index === selectedIndex" class="object-top" />
      </NuxtLink>
      <div class="px-5 pt-4.5 pb-3">
        <div class="title-box [--title-max:3.75rem]">
          <h2 class="poster-title line-clamp-3 pb-[0.18em]" :style="titleFit(movie.title)">{{ movie.title }}</h2>
        </div>
        <p class="mt-1.5 font-semibold">{{ [yearOf(movie.releaseDate), names(movie.genres)].filter(Boolean).join(', ') }}. {{ t('home.imdb', { rating: formatRating(movie.rating) }) }}</p>
        <p class="mt-0.5 line-clamp-2">{{ movie.description }}</p>
        <div class="mt-4 flex gap-2.5">
          <NuxtLink :to="`/movies/${movie.id}`" class="btn btn-accent flex-1" @click="mark(movie.id)">{{ t('home.open') }}</NuxtLink>
          <button type="button" class="btn btn-line size-[52px] p-0!" :aria-label="t('home.random')" @click="emit('random')">
            <svg width="22" height="22" viewBox="0 0 22 22" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M2 6h3.5c5 0 6 10 11 10H20M2 16h3.5c1.9 0 3.2-1.5 4.3-3.3M12 8.6C13.1 7.1 14.5 6 16.5 6H20M17 3l3 3-3 3M17 13l3 3-3 3" />
            </svg>
          </button>
        </div>
      </div>
    </section>
    <section :aria-label="t('home.allMovies')" class="band flex h-full w-full flex-none snap-start flex-col justify-end px-5 pb-[calc(var(--nav-h)+12px)]">
      <p class="display text-[5rem] leading-[0.84]">{{ t('home.more') }}</p>
      <NuxtLink to="/movies" class="btn btn-ink mt-7">{{ t('home.moreAction') }}</NuxtLink>
    </section>
  </div>
</template>
