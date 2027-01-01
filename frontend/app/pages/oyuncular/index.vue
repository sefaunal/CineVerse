<script setup lang="ts">
import { formatCount } from '~/utils/format'

const PAGE_SIZE = 40
const api = useApi()
const route = useRoute()
const q = computed(() => (typeof route.query.ara === 'string' ? route.query.ara.trim().slice(0, 100) : ''))
const page = computed(() => Math.max(0, (Number.parseInt(String(route.query.sayfa), 10) || 1) - 1))
const draft = ref(q.value)
watch(q, (value) => { draft.value = value })

const link = (ara: string, target = 0) => ({
  path: '/oyuncular',
  query: { ...(ara && { ara }), ...(target > 0 && { sayfa: String(target + 1) }) },
})

const { data: actors, refresh } = await usePageData('actor-list', () => api.actors.list({ q: q.value, page: page.value, size: PAGE_SIZE }))
watch([q, page], async ([, now], [, before]) => {
  await refresh()
  if (now !== before) {
    window.scrollTo({ top: 0 })
  }
})

const summary = computed(() => {
  const { totalItems } = actors.value
  if (!totalItems) {
    return q.value ? `“${q.value}” adında oyuncu yok.` : 'Katalogda henüz oyuncu yok.'
  }
  return `${formatCount(totalItems)} oyuncu`
})

useSeoMeta({ title: 'Oyuncular', description: 'Katalogdaki oyuncular ve oynadıkları filmler.', ogTitle: 'Oyuncular' })
</script>

<template>
  <div>
    <PageBand title="Oyuncular" />
    <div class="gutter py-8">
      <div class="mb-7 flex flex-wrap items-center gap-x-4 gap-y-3">
        <p role="status" class="mr-auto font-semibold">{{ summary }}</p>
        <form role="search" class="flex w-full gap-2 sm:w-auto" @submit.prevent="navigateTo(link(draft.trim()))">
          <label for="actor-q" class="sr-only">Oyuncu adı</label>
          <input id="actor-q" v-model="draft" type="search" name="ara" placeholder="Oyuncu adı" maxlength="100" class="field min-w-0 sm:w-64">
          <button type="submit" class="btn btn-sm btn-ink min-h-12!">Ara</button>
        </form>
      </div>
      <ul v-if="actors.items.length" class="poster-grid">
        <li v-for="actor in actors.items" :key="actor.id"><ActorTile :actor="actor" /></li>
      </ul>
      <PagerNav :page="page" :total-pages="actors.totalPages" :to="target => link(q, target)" />
    </div>
  </div>
</template>
