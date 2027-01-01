<script setup lang="ts">
import type { Actor } from '#shared/types/api'

defineProps<{ actor: Actor }>()
</script>

<template>
  <NuxtLink :to="`/oyuncular/${actor.id}`" class="group block rounded-[14px]">
    <ActorPhoto :actor="actor" class="aspect-4/5 rounded-[14px]" />
    <span class="mt-3 block text-[19px] leading-tight font-bold group-hover:underline">{{ actor.name }}</span>
  </NuxtLink>
</template>
