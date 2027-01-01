<script setup lang="ts">
defineProps<{ message: string }>()
</script>

<template>
  <!-- In the panel the background is the colour of the movie, where red text may be unreadable, so errors bring their own. -->
  <p class="mt-1.5 w-fit rounded-md bg-raised px-2 py-0.5 text-sm font-semibold text-danger-text">{{ message }}</p>
</template>
