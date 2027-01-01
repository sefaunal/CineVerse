<script setup lang="ts">
import type { RouteLocationRaw } from 'vue-router'

const { t } = useI18n()

/** Links when addresses are given, buttons otherwise. Page numbers start at 0. */
const { page, totalPages } = defineProps<{ page: number, totalPages: number, to?: (page: number) => RouteLocationRaw }>()
const emit = defineEmits<{ change: [page: number] }>()
const steps = computed(() => [
  { label: t('pager.previous'), target: page - 1, on: page > 0 },
  { label: t('pager.next'), target: page + 1, on: page + 1 < totalPages },
])
</script>

<template>
  <nav v-if="totalPages > 1 || page > 0" :aria-label="t('pager.label')" class="mt-10 flex flex-wrap items-center gap-3">
    <template v-for="(step, index) in steps" :key="step.label">
      <span v-if="index === 1" class="px-2 font-semibold">{{ t('pager.position', { page: page + 1, total: Math.max(totalPages, 1) }) }}</span>
      <NuxtLink v-if="to && step.on" :to="to(step.target)" class="btn btn-sm btn-line">{{ step.label }}</NuxtLink>
      <button v-else type="button" class="btn btn-sm btn-line" :disabled="!step.on" @click="emit('change', step.target)">{{ step.label }}</button>
    </template>
  </nav>
</template>
