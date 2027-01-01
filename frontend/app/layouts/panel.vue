<script setup lang="ts">
const route = useRoute()
const links = [
  { to: '/yonetim/filmler', label: 'Filmler' },
  { to: '/yonetim/oyuncular', label: 'Oyuncular' },
  { to: '/yonetim/turler', label: 'Türler' },
  { to: '/yonetim/diller', label: 'Diller' },
  { to: '/yonetim/uyeler', label: 'Üyeler' },
]
</script>

<template>
  <div class="flex min-h-svh flex-col bg-white text-night lg:flex-row">
    <aside class="flex flex-wrap items-center gap-x-6 gap-y-3 bg-night px-5 py-4 text-cream lg:sticky lg:top-0 lg:h-svh lg:w-[220px] lg:flex-none lg:flex-col lg:items-stretch lg:gap-6 lg:py-6">
      <BrandLink />
      <nav aria-label="Panel" class="order-last -mx-1 flex w-full flex-wrap gap-1 font-semibold lg:order-none lg:mx-0 lg:flex-col lg:flex-nowrap">
        <NuxtLink
          v-for="link in links" :key="link.to" :to="link.to" class="flex min-h-11 flex-none items-center rounded-[10px] px-3.5 hover:underline"
          :class="route.path === link.to && 'bg-cream text-night'" :aria-current="route.path === link.to ? 'page' : undefined"
        >{{ link.label }}</NuxtLink>
      </nav>
      <NuxtLink to="/" class="ml-auto flex min-h-11 items-center px-3.5 font-semibold hover:underline lg:mt-auto lg:ml-0">Siteye dön</NuxtLink>
    </aside>
    <div class="min-w-0 flex-1"><slot /></div>
  </div>
</template>
