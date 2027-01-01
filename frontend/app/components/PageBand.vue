<script setup lang="ts">
defineProps<{ title: string }>()
</script>

<template>
  <div class="gutter bg-night pt-6 pb-8 text-cream [--bg:var(--color-night)] [--ink:var(--color-cream)] md:pt-12">
    <h1 class="display text-[clamp(4rem,12vw,10rem)] leading-[0.82]">{{ title }}</h1>
    <slot />
  </div>
</template>
