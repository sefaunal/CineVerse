<script setup lang="ts">
import { names, titleFit, yearOf } from '~/utils/format'
import { parseTrailer } from '~/utils/trailer'

definePageMeta({ layout: 'stage' })

const { t } = useI18n()
const { formatDay, formatRating } = useFormat()
const api = useApi()
const id = String(useRoute().params.id)
const { nameFor } = useMorph()
const trailerOpen = ref(false)

const { data } = await usePageData(`movie-${id}`, async () => {
  const [movie, similar, comments] = await Promise.all([api.movies.get(id), api.movies.similar(id), api.comments.list(id)])
  return { movie, similar, comments }
})
const movie = computed(() => data.value.movie)
const trailer = computed(() => parseTrailer(movie.value.trailerUrl))

usePageTheme(() => movie.value.theme)
const title = computed(() => `${movie.value.title} (${yearOf(movie.value.releaseDate)})`)
const summary = computed(() => movie.value.description.replace(/\s+/g, ' ').slice(0, 200))
useSeoMeta({
  title,
  description: summary,
  ogTitle: title,
  ogDescription: summary,
  ogType: 'video.movie',
  ogImage: useAbsoluteUrl(() => movie.value.posterUrl),
  ogImageAlt: () => t('movie.posterAlt', { title: movie.value.title }),
})
</script>

<template>
  <div class="bg-bg text-ink max-xl:pb-(--nav-h)">
    <StageHero>
      <template #poster>
        <div class="h-full" :style="nameFor(movie.id)">
          <PosterImage :src="movie.posterUrl" :title="movie.title" :alt="t('movie.posterAlt', { title: movie.title })" eager class="max-md:object-top" />
        </div>
      </template>
      <div class="title-box gutter pt-6 pb-4 [--title-max:min(15vw,30svh,13.75rem)] max-md:[--title-max:6.5rem] md:pb-20">
        <h1 class="poster-title" :style="titleFit(movie.title)">{{ movie.title }}</h1>
        <p class="mt-5 font-semibold">{{ [yearOf(movie.releaseDate), names(movie.genres), names(movie.languages)].filter(Boolean).join(', ') }}</p>
        <div v-if="trailer" class="mt-7">
          <button v-if="trailer.embedUrl" type="button" class="btn btn-accent min-h-14 pr-7 pl-5.5" @click="trailerOpen = true">
            <svg width="18" height="20" viewBox="0 0 18 20" fill="currentColor" aria-hidden="true"><path d="M1 1l16 9-16 9z" /></svg>{{ t('movie.trailer') }}
          </button>
          <a v-else :href="trailer.url" target="_blank" rel="noopener noreferrer" class="btn btn-accent min-h-14">
            {{ t('movie.trailer') }}<span class="sr-only"> {{ t('movie.newTab') }}</span>
            <svg width="16" height="16" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="2.2" aria-hidden="true"><path d="M4 12L13 3M6 3h7v7" /></svg>
          </a>
        </div>
      </div>
    </StageHero>

    <section :aria-label="t('movie.details')" class="gutter grid gap-x-[clamp(32px,6vw,96px)] gap-y-12 py-12 md:grid-cols-2 md:py-18">
      <p class="text-[clamp(1.375rem,2.2vw,1.875rem)] leading-[1.35] font-medium text-pretty whitespace-pre-line">{{ movie.description }}</p>
      <dl class="grid grid-cols-2 content-start gap-x-6 gap-y-7">
        <div><dt>{{ t('movie.imdb') }}</dt><dd class="display text-7xl leading-none text-accent">{{ formatRating(movie.rating) }}</dd></div>
        <div>
          <dt>{{ t('movie.released') }}</dt>
          <dd><span class="display block text-7xl leading-none">{{ yearOf(movie.releaseDate) }}</span>{{ formatDay(movie.releaseDate) }}</dd>
        </div>
        <div><dt>{{ t('movie.genre') }}</dt><dd class="text-xl font-bold">{{ names(movie.genres) }}</dd></div>
        <div><dt>{{ t('movie.language') }}</dt><dd class="text-xl font-bold">{{ names(movie.languages) }}</dd></div>
      </dl>
    </section>

    <section v-if="movie.actors.length" aria-labelledby="cast-title" class="gutter pb-20">
      <h2 id="cast-title" class="display mb-6 text-[56px] leading-none">{{ t('movie.cast') }}</h2>
      <ul class="grid grid-cols-[repeat(auto-fill,minmax(min(100%,150px),1fr))] gap-x-4 gap-y-7 md:grid-cols-[repeat(auto-fill,minmax(190px,1fr))]">
        <li v-for="actor in movie.actors" :key="actor.id"><ActorTile :actor="actor" /></li>
      </ul>
    </section>

    <MovieComments :movie-id="movie.id" :initial="data.comments" />

    <section v-if="data.similar.length" aria-labelledby="similar-title" class="gutter py-18">
      <h2 id="similar-title" class="display mb-6 text-[56px] leading-none">{{ t('movie.similar') }}</h2>
      <ul class="grid grid-cols-2 gap-x-4 gap-y-7 lg:grid-cols-4">
        <li v-for="item in data.similar" :key="item.id"><MovieTile :movie="item" /></li>
      </ul>
    </section>

    <TrailerDialog v-if="trailer?.embedUrl" v-model:open="trailerOpen" :embed-url="trailer.embedUrl" :title="movie.title" />
  </div>
</template>
