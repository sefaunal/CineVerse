<script setup lang="ts">
import { initialOf } from '~/utils/format'

defineProps<{ name: string, url: string | null }>()
</script>

<template>
  <span class="grid size-11 shrink-0 place-items-center overflow-hidden rounded-full border-2 border-current bg-bg font-bold text-ink" aria-hidden="true">
    <img v-if="url" :src="url" alt="" class="size-full object-cover">
    <template v-else>{{ initialOf(name) }}</template>
  </span>
</template>
