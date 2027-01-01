<script setup lang="ts">
import type { Actor } from '#shared/types/api'

/**
 * `full` is the large photo on the stage; everywhere else the small version is used. Actors without a photo get one of the
 * design colours instead of a grey silhouette.
 */
const COLORS = [['#f4836a', '#2b0b12'], ['#0c3a4e', '#fdf4dc'], ['#c3e2ea', '#0d2b3a'], ['#fbd055', '#14301f'], ['#451029', '#ffeadb']] as const

const { actor, full = false } = defineProps<{ actor: Pick<Actor, 'id' | 'name' | 'photoUrl' | 'photoThumbUrl'>, full?: boolean }>()
const photo = computed(() => (full ? actor.photoUrl : actor.photoThumbUrl))
const { initialOf } = useFormat()
const color = computed(() => COLORS[Array.from(actor.id).reduce((sum, char) => sum + char.charCodeAt(0), 0) % COLORS.length]!)
</script>

<template>
  <span class="@container block overflow-hidden" :style="{ background: color[0], color: color[1] }">
    <img v-if="photo" :src="photo" alt="" :loading="full ? 'eager' : 'lazy'" decoding="async" class="size-full object-cover">
    <span v-else class="display grid size-full place-items-center text-[70cqi] leading-none" aria-hidden="true">{{ initialOf(actor.name) }}</span>
  </span>
</template>
