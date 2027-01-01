<script setup lang="ts">
defineProps<{ message: string }>()
</script>

<template>
  <div role="alert">
    <p v-if="message" class="rounded-[10px] bg-danger px-4 py-3 font-semibold text-white">{{ message }}</p>
  </div>
</template>
