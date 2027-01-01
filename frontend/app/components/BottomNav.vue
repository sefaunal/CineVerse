<script setup lang="ts">
const { t } = useI18n()
const me = useMe()
const searchOpen = useSearchOpen()
const route = useRoute()

const isMovies = computed(() => route.path === '/' || route.path.startsWith('/movies'))
const isActors = computed(() => route.path.startsWith('/actors'))
const isAccount = computed(() => ['/account', '/login', '/register'].includes(route.path))
const item = (on: boolean) => ['grid place-items-center rounded-[26px]', on ? 'bg-pill-ink text-pill' : '']
</script>

<template>
  <nav :aria-label="t('nav.bottom')" class="fixed inset-x-3 bottom-3.5 z-20 mx-auto grid h-16 max-w-lg grid-cols-4 rounded-[32px] bg-pill p-1.5 text-sm font-semibold text-pill-ink xl:hidden">
    <NuxtLink to="/" :class="item(isMovies)" :aria-current="isMovies ? 'page' : undefined">{{ t('nav.movies') }}</NuxtLink>
    <button type="button" :class="item(false)" @click="searchOpen = true">{{ t('nav.search') }}</button>
    <NuxtLink to="/actors" :class="item(isActors)" :aria-current="isActors ? 'page' : undefined">{{ t('nav.actors') }}</NuxtLink>
    <NuxtLink :to="me ? '/account' : '/login'" :class="item(isAccount)" :aria-current="isAccount ? 'page' : undefined">
      {{ me ? t('nav.account') : t('nav.login') }}
    </NuxtLink>
  </nav>
</template>
