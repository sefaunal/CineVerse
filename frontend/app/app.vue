<script setup lang="ts">
import display from '@fontsource-variable/big-shoulders-display/files/big-shoulders-display-latin-wght-normal.woff2?url'
import displayExt from '@fontsource-variable/big-shoulders-display/files/big-shoulders-display-latin-ext-wght-normal.woff2?url'
import text from '@fontsource-variable/instrument-sans/files/instrument-sans-latin-wght-normal.woff2?url'
import textExt from '@fontsource-variable/instrument-sans/files/instrument-sans-latin-ext-wght-normal.woff2?url'

useHead({
  link: [display, displayExt, text, textExt].map(href => ({
    rel: 'preload' as const, as: 'font' as const, type: 'font/woff2' as const, crossorigin: '' as const, href,
  })),
})
useSeoMeta({ ogSiteName: 'CineVerse', ogType: 'website', twitterCard: 'summary_large_image' })
useDocument()
usePageTheme(null)
</script>

<template>
  <div>
    <NuxtRouteAnnouncer />
    <NuxtLayout>
      <NuxtPage />
    </NuxtLayout>
    <SearchDialog />
    <PreferencesDialog />
  </div>
</template>
