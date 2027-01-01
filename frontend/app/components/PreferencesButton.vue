<script setup lang="ts">
const { t, locale } = useI18n()
const open = usePreferencesOpen()
</script>

<template>
  <button
    type="button" aria-haspopup="dialog" class="inline-flex min-h-11 items-center gap-2 rounded-[22px] px-3 font-semibold hover:underline"
    @click="open = true"
  >
    <span class="sr-only">{{ t('preferences.title') }}</span>
    <svg width="20" height="20" viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
      <circle cx="10" cy="10" r="8" /><path d="M10 2a8 8 0 0 1 0 16z" fill="currentColor" stroke="none" />
    </svg>
    <span class="uppercase">{{ locale }}</span>
  </button>
</template>
