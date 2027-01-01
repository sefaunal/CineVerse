<script setup lang="ts">
defineProps<{ title: string }>()
</script>

<template>
  <div class="band gutter pt-6 pb-8 md:pt-12">
    <h1 class="display text-[clamp(4rem,12vw,10rem)] leading-[0.82]">{{ title }}</h1>
    <slot />
  </div>
</template>
