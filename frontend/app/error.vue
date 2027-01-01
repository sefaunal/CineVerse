<script setup lang="ts">
import type { NuxtError } from '#app'
import { NIGHT } from '~/utils/theme'

const { error } = defineProps<{ error: NuxtError }>()

const status = computed(() => error.statusCode || 500)
const copy = computed(() => {
  if (status.value === 404) {
    return { title: 'Bu sayfa yok', text: 'Aradığın film, oyuncu ya da sayfa kaldırılmış olabilir.' }
  }
  if (status.value === 403) {
    return { title: 'Burası sana kapalı', text: 'Bu sayfa yalnızca yöneticilere açık.' }
  }
  return { title: 'Bir şeyler ters gitti', text: 'Sorun bizde. Biraz sonra tekrar dene.' }
})

usePageTheme(NIGHT, NIGHT)
useHead({ title: () => copy.value.title, titleTemplate: '%s | CineVerse' })
const retry = () => reloadNuxtApp({ force: true })
</script>

<template>
  <div class="flex min-h-svh flex-col">
    <header class="gutter py-5">
      <BrandLink />
    </header>
    <main class="gutter flex flex-1 flex-col justify-end pb-16">
      <p class="display text-[clamp(7rem,30vw,24rem)] leading-[0.78]">{{ status }}</p>
      <h1 class="mt-8 text-2xl font-bold">{{ copy.title }}</h1>
      <p class="mt-2 max-w-md text-lg">{{ copy.text }}</p>
      <div class="mt-7 flex flex-wrap gap-3">
        <button v-if="status >= 500" type="button" class="btn btn-ink" @click="retry">Tekrar dene</button>
        <button type="button" class="btn" :class="status >= 500 ? 'btn-line' : 'btn-ink'" @click="clearError({ redirect: '/' })">
          Ana sayfaya dön
        </button>
      </div>
    </main>
  </div>
</template>
