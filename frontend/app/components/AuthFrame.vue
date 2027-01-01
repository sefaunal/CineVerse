<script setup lang="ts">
defineProps<{ title: string }>()
</script>

<template>
  <div class="grid flex-1 lg:grid-cols-[minmax(0,5fr)_minmax(0,4fr)]">
    <div class="band gutter flex flex-col justify-end pt-4 pb-8 lg:pb-16">
      <h1 class="display text-[clamp(4.5rem,13vw,13rem)] leading-[0.8]">{{ title }}</h1>
    </div>
    <div class="gutter flex flex-col justify-center py-10"><div class="w-full max-w-md"><slot /></div></div>
  </div>
</template>
