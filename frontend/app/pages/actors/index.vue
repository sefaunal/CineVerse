<script setup lang="ts">
import { queryPage, queryText } from '~/utils/query'

const PAGE_SIZE = 40
const { t } = useI18n()
const { formatCount } = useFormat()
const api = useApi()
const route = useRoute()
const q = computed(() => queryText(route.query.q))
const page = computed(() => queryPage(route.query.page))
const draft = ref(q.value)
watch(q, (value) => { draft.value = value })

const link = (query: string, target = 0) => ({
  path: '/actors',
  query: { ...(query && { q: query }), ...(target > 0 && { page: String(target + 1) }) },
})

const { data: actors, refresh, failure } = await usePageData('actor-list', () => api.actors.list({ q: q.value, page: page.value, size: PAGE_SIZE }))
watch([q, page], async ([, now], [, before]) => {
  await refresh()
  if (now !== before) {
    window.scrollTo({ top: 0 })
  }
})

const summary = computed(() => {
  const { totalItems } = actors.value
  if (!totalItems) {
    return q.value ? t('actors.noneNamed', { query: q.value }) : t('actors.none')
  }
  return t('actors.count', { count: formatCount(totalItems) }, totalItems)
})

useSeoMeta({ title: () => t('actors.heading'), description: () => t('actors.description'), ogTitle: () => t('actors.heading') })
</script>

<template>
  <div>
    <PageBand :title="t('actors.heading')" />
    <div class="gutter py-8">
      <div class="mb-7 flex flex-wrap items-center gap-x-4 gap-y-3">
        <p role="status" class="mr-auto min-w-0 wrap-anywhere font-semibold">{{ failure || summary }}</p>
        <button v-if="failure" type="button" class="btn btn-sm btn-ink" @click="refresh">{{ t('common.retry') }}</button>
        <form role="search" class="flex w-full gap-2 sm:w-auto" @submit.prevent="navigateTo(link(draft.trim()))">
          <label for="actor-q" class="sr-only">{{ t('actors.searchLabel') }}</label>
          <input id="actor-q" v-model="draft" type="search" name="q" :placeholder="t('actors.searchLabel')" maxlength="100" class="field min-w-0 sm:w-64">
          <button type="submit" class="btn btn-sm btn-ink min-h-12!">{{ t('nav.search') }}</button>
        </form>
      </div>
      <ul v-if="actors.items.length" class="poster-grid">
        <li v-for="actor in actors.items" :key="actor.id"><ActorTile :actor="actor" /></li>
      </ul>
      <PagerNav :page="page" :total-pages="actors.totalPages" :to="target => link(q, target)" />
    </div>
  </div>
</template>
