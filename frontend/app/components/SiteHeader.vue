<script setup lang="ts">
/** overPoster: sağda tam boy afiş varken başlık yalnızca sol sütunu kullanır. */
const { overPoster = false } = defineProps<{ overPoster?: boolean }>()

const me = useMe()
const searchOpen = useSearchOpen()
const route = useRoute()
const links = [
  { to: '/filmler', label: 'Filmler' },
  { to: '/oyuncular', label: 'Oyuncular' },
]
</script>

<template>
  <header
    class="gutter flex items-center gap-x-8 py-5"
    :class="overPoster && 'md:w-[calc(100%-var(--poster-w))] md:pr-8'"
  >
    <BrandLink />
    <nav aria-label="Ana menü" class="hidden gap-6 font-semibold lg:flex">
      <NuxtLink
        v-for="link in links" :key="link.to" :to="link.to"
        class="border-b-3 py-2.5 hover:border-current"
        :class="route.path.startsWith(link.to) ? 'border-current' : 'border-transparent'"
        :aria-current="route.path.startsWith(link.to) ? 'page' : undefined"
      >{{ link.label }}</NuxtLink>
    </nav>
    <div class="ml-auto hidden items-center gap-2.5 md:flex">
      <button type="button" class="btn btn-sm btn-ink" @click="searchOpen = true">
        <IconSearch />
        <span :class="overPoster ? 'max-xl:sr-only' : 'max-lg:sr-only'">Film, oyuncu, tür ara</span>
      </button>
      <NuxtLink v-if="me" to="/hesap" :aria-label="`Hesabım, ${me.firstName}`" class="rounded-full">
        <UserAvatar :name="me.firstName" :url="me.avatarUrl" />
      </NuxtLink>
      <NuxtLink v-else to="/giris" class="btn btn-sm btn-line whitespace-nowrap">Giriş yap</NuxtLink>
    </div>
  </header>
</template>
