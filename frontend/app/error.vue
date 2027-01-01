<script setup lang="ts">
import type { NuxtError } from '#app'
import { STAGE } from '~/utils/theme'

const { error } = defineProps<{ error: NuxtError }>()

const { t } = useI18n()
const status = computed(() => error.statusCode || 500)
const copy = computed(() => {
  if (status.value === 404) {
    return { title: t('errorPage.notFoundTitle'), text: t('errorPage.notFoundText') }
  }
  if (status.value === 403) {
    return { title: t('errorPage.forbiddenTitle'), text: t('errorPage.forbiddenText') }
  }
  return { title: t('errorPage.failedTitle'), text: t('errorPage.failedText') }
})

useDocument()
usePageTheme(STAGE, STAGE)
useHead({ title: () => copy.value.title, titleTemplate: '%s | CineVerse' })
const retry = () => reloadNuxtApp({ force: true })
</script>

<template>
  <div class="flex min-h-svh flex-col">
    <header class="gutter flex items-center justify-between py-5">
      <BrandLink />
      <PreferencesButton />
    </header>
    <main class="gutter flex flex-1 flex-col justify-end pb-16">
      <p class="display text-[clamp(7rem,30vw,24rem)] leading-[0.78] text-accent">{{ status }}</p>
      <h1 class="mt-8 text-2xl font-bold">{{ copy.title }}</h1>
      <p class="mt-2 max-w-md text-lg">{{ copy.text }}</p>
      <div class="mt-7 flex flex-wrap gap-3">
        <button v-if="status >= 500" type="button" class="btn btn-ink" @click="retry">{{ t('common.retry') }}</button>
        <button type="button" class="btn" :class="status >= 500 ? 'btn-line' : 'btn-ink'" @click="clearError({ redirect: '/' })">
          {{ t('errorPage.home') }}
        </button>
      </div>
    </main>
    <PreferencesDialog />
  </div>
</template>
