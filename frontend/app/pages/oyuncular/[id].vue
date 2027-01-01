<script setup lang="ts">
import { formatCount, titleFit } from '~/utils/format'
import { NIGHT } from '~/utils/theme'

const PAGE_SIZE = 24

definePageMeta({ layout: 'stage' })

const api = useApi()
const id = String(useRoute().params.id)

const { data } = await usePageData(`actor-${id}`, async () => {
  const [actor, movies] = await Promise.all([api.actors.get(id), api.movies.list({ actorId: id, sort: 'release', size: PAGE_SIZE })])
  return { actor, movies }
})
const actor = computed(() => data.value.actor)
const more = useForm()

async function loadMore() {
  const { movies } = data.value
  const next = await more.submit(() => api.movies.list({ actorId: id, sort: 'release', size: PAGE_SIZE, page: movies.page + 1 }))
  if (next) {
    data.value.movies = { ...next, items: [...movies.items, ...next.items] }
  }
}

usePageTheme(NIGHT, NIGHT)
useSeoMeta({
  title: () => actor.value.name,
  description: () => `${actor.value.name} ve oynadığı filmler.`,
  ogTitle: () => actor.value.name,
  ogType: 'profile',
  ogImage: useAbsoluteUrl(() => actor.value.photoUrl),
})
</script>

<template>
  <div class="max-lg:pb-(--nav-h)">
    <StageHero>
      <template #poster><ActorPhoto :actor="actor" eager class="size-full" /></template>
      <div class="title-box gutter pt-6 pb-4 [--title-max:min(15vw,30svh,13.75rem)] max-md:[--title-max:6.5rem] md:pb-20">
        <h1 class="poster-title" :style="titleFit(actor.name)">{{ actor.name }}</h1>
        <p class="mt-5 text-lg font-semibold">
          {{ data.movies.totalItems ? `Katalogda ${formatCount(data.movies.totalItems)} filmi var` : 'Katalogda henüz filmi yok' }}
        </p>
      </div>
    </StageHero>
    <section v-if="data.movies.items.length" aria-labelledby="actor-movies" class="gutter bg-white py-18 text-night">
      <h2 id="actor-movies" class="display mb-6 text-[56px] leading-none">Filmleri</h2>
      <ul class="poster-grid">
        <li v-for="movie in data.movies.items" :key="movie.id"><MovieTile :movie="movie" /></li>
      </ul>
      <button v-if="data.movies.items.length < data.movies.totalItems" type="button" class="btn btn-line mt-10" :disabled="more.pending.value" @click="loadMore">
        Daha fazla film
      </button>
      <FormMessage class="mt-3" :message="more.message.value" />
    </section>
  </div>
</template>
