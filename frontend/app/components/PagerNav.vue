<script setup lang="ts">
import type { RouteLocationRaw } from 'vue-router'

/** Adres verilirse bağlantı, verilmezse düğme olarak çalışır. Sayfa numaraları 0'dan başlar. */
const { page, totalPages } = defineProps<{ page: number, totalPages: number, to?: (page: number) => RouteLocationRaw }>()
const emit = defineEmits<{ change: [page: number] }>()
const steps = computed(() => [
  { label: 'Önceki', target: page - 1, on: page > 0 },
  { label: 'Sonraki', target: page + 1, on: page + 1 < totalPages },
])
</script>

<template>
  <nav v-if="totalPages > 1 || page > 0" aria-label="Sayfalar" class="mt-10 flex flex-wrap items-center gap-3">
    <template v-for="(step, index) in steps" :key="step.label">
      <span v-if="index === 1" class="px-2 font-semibold">{{ page + 1 }} / {{ Math.max(totalPages, 1) }}</span>
      <NuxtLink v-if="to && step.on" :to="to(step.target)" class="btn btn-sm btn-line">{{ step.label }}</NuxtLink>
      <button v-else type="button" class="btn btn-sm btn-line" :disabled="!step.on" @click="emit('change', step.target)">{{ step.label }}</button>
    </template>
  </nav>
</template>
