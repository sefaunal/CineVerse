<script setup lang="ts">
/** overPoster: with a full-height poster on the right, the header only uses the left column. */
const { overPoster = false } = defineProps<{ overPoster?: boolean }>()

const { t } = useI18n()
const me = useMe()
const searchOpen = useSearchOpen()
const route = useRoute()
const links = computed(() => [
  { to: '/movies', label: t('nav.movies') },
  { to: '/actors', label: t('nav.actors') },
])
</script>

<template>
  <header
    class="gutter @container py-5"
    :class="overPoster && 'md:w-[calc(100%-var(--poster-w))] md:pr-8'"
  >
    <div class="flex items-center gap-x-6">
      <BrandLink />
      <nav :aria-label="t('nav.main')" class="hidden gap-6 font-semibold xl:flex">
        <NuxtLink
          v-for="link in links" :key="link.to" :to="link.to"
          class="border-b-3 py-2.5 hover:border-current"
          :class="route.path.startsWith(link.to) ? 'border-current' : 'border-transparent'"
          :aria-current="route.path.startsWith(link.to) ? 'page' : undefined"
        >{{ link.label }}</NuxtLink>
      </nav>
      <div class="ml-auto flex items-center gap-2">
        <PreferencesButton />
        <button type="button" class="btn btn-sm btn-ink max-md:hidden" @click="searchOpen = true">
          <IconSearch />
          <span class="sr-only @min-[620px]:not-sr-only @min-[780px]:hidden!">{{ t('nav.search') }}</span>
          <span class="hidden @min-[780px]:inline">{{ t('nav.searchHint') }}</span>
        </button>
        <NuxtLink v-if="me" to="/account" :aria-label="t('nav.accountOf', { name: me.firstName })" class="rounded-full max-xl:hidden">
          <UserAvatar :name="me.firstName" :url="me.avatarUrl" />
        </NuxtLink>
        <NuxtLink v-else to="/login" class="btn btn-sm btn-line whitespace-nowrap max-xl:hidden">{{ t('nav.login') }}</NuxtLink>
      </div>
    </div>
  </header>
</template>
