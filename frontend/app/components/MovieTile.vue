<script setup lang="ts">
import type { MovieCard } from '#shared/types/api'
import { names, yearOf } from '~/utils/format'
import { themeVars } from '~/utils/theme'

const { movie, note } = defineProps<{ movie: MovieCard, note?: string }>()
const { mark, nameFor } = useMorph()
</script>

<template>
  <NuxtLink :to="`/movies/${movie.id}`" class="group block rounded-xl" @click="mark(movie.id)">
    <span
      class="palette block aspect-2/3 overflow-hidden rounded-xl bg-bg transition-shadow group-hover:shadow-[0_0_0_4px_var(--bg)]"
      :style="{ ...themeVars(movie.theme), ...nameFor(movie.id) }"
    >
      <PosterImage :src="movie.posterThumbUrl" :title="movie.title" />
    </span>
    <span class="mt-2.5 block text-lg leading-tight font-bold group-hover:underline">{{ movie.title }}</span>
    <span class="mt-0.5 block">{{ note ?? [yearOf(movie.releaseDate), names(movie.genres.slice(0, 2))].filter(Boolean).join(', ') }}</span>
  </NuxtLink>
</template>
