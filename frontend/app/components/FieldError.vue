<script setup lang="ts">
defineProps<{ message: string }>()
</script>

<template>
  <!-- Panelde zemin filmin rengidir; kırmızı yazı orada okunmayabileceği için hata kendi beyaz zeminini taşır. -->
  <p class="mt-1.5 w-fit rounded-md bg-white px-2 py-0.5 text-sm font-semibold text-danger">{{ message }}</p>
</template>
