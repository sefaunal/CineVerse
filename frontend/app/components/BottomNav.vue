<script setup lang="ts">
const me = useMe()
const searchOpen = useSearchOpen()
const route = useRoute()

const isMovies = computed(() => route.path === '/' || route.path.startsWith('/filmler'))
const isActors = computed(() => route.path.startsWith('/oyuncular'))
const isAccount = computed(() => ['/hesap', '/giris', '/kayit'].includes(route.path))
const item = (on: boolean) => ['grid place-items-center rounded-[26px]', on ? 'bg-cream text-night' : '']
</script>

<template>
  <nav aria-label="Alt menü" class="fixed inset-x-3 bottom-3.5 z-20 mx-auto grid h-16 max-w-lg grid-cols-4 rounded-[32px] bg-night p-1.5 text-sm font-semibold text-cream lg:hidden">
    <NuxtLink to="/" :class="item(isMovies)" :aria-current="isMovies ? 'page' : undefined">Filmler</NuxtLink>
    <button type="button" :class="item(false)" @click="searchOpen = true">Ara</button>
    <NuxtLink to="/oyuncular" :class="item(isActors)" :aria-current="isActors ? 'page' : undefined">Oyuncular</NuxtLink>
    <NuxtLink :to="me ? '/hesap' : '/giris'" :class="item(isAccount)" :aria-current="isAccount ? 'page' : undefined">
      {{ me ? 'Hesap' : 'Giriş' }}
    </NuxtLink>
  </nav>
</template>
