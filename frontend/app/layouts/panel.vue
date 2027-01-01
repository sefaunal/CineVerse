<script setup lang="ts">
const { t } = useI18n()
const route = useRoute()
const links = computed(() => [
  { to: '/admin/movies', label: t('admin.movies') },
  { to: '/admin/actors', label: t('admin.actors') },
  { to: '/admin/genres', label: t('admin.genres') },
  { to: '/admin/languages', label: t('admin.languages') },
  { to: '/admin/members', label: t('admin.members') },
])
</script>

<template>
  <div class="flex min-h-svh flex-col lg:flex-row">
    <aside class="band flex flex-wrap items-center gap-x-2 gap-y-3 px-5 py-4 lg:sticky lg:top-0 lg:h-svh lg:w-[220px] lg:flex-none lg:flex-col lg:items-stretch lg:gap-6 lg:py-6">
      <BrandLink class="mr-auto lg:mr-0" />
      <nav :aria-label="t('admin.menu')" class="order-last -mx-1 flex w-full flex-wrap gap-1 font-semibold lg:order-none lg:mx-0 lg:flex-col lg:flex-nowrap">
        <NuxtLink
          v-for="link in links" :key="link.to" :to="link.to" class="flex min-h-11 flex-none items-center rounded-[10px] px-3.5 hover:underline"
          :class="route.path === link.to && 'bg-ink text-bg'" :aria-current="route.path === link.to ? 'page' : undefined"
        >{{ link.label }}</NuxtLink>
      </nav>
      <PreferencesButton class="lg:mt-auto lg:self-start" />
      <NuxtLink to="/" class="flex min-h-11 items-center px-3.5 font-semibold hover:underline max-sm:px-1 lg:-mt-4">{{ t('admin.backToSite') }}</NuxtLink>
    </aside>
    <div class="min-w-0 flex-1"><slot /></div>
  </div>
</template>
