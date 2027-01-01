<script setup lang="ts">
const { t } = useI18n()
const me = useMe()
const isAdmin = computed(() => me.value?.role === 'ADMIN')
/** Five movie colours of the design, standing in for the curtain until the catalogue fills up. */
const stripes = ['#f4836a', '#0c3a4e', '#c3e2ea', '#fbd055', '#6f1c38']
</script>

<template>
  <StageHero class="max-xl:pb-(--nav-h)">
    <template #poster>
      <div class="flex h-full" aria-hidden="true">
        <span v-for="(color, index) in stripes" :key="color" class="stripe flex-1" :style="{ background: color, animationDelay: `${index * 70}ms` }" />
      </div>
    </template>
    <div class="gutter pt-8 pb-10 md:pb-20">
      <h1 class="display text-[clamp(4rem,min(11vw,19svh),10.25rem)] leading-[0.84] pb-[0.1em]">{{ t('home.emptyTitle') }}</h1>
      <template v-if="isAdmin">
        <p class="mt-3 max-w-[430px] text-lg">{{ t('home.emptyAdmin') }}</p>
        <div class="mt-7 flex flex-wrap gap-3">
          <NuxtLink to="/admin/movies?new=1" class="btn btn-accent">{{ t('home.addFirst') }}</NuxtLink>
          <NuxtLink to="/admin/genres" class="btn btn-line">{{ t('home.editGenres') }}</NuxtLink>
        </div>
      </template>
      <p v-else class="mt-6 max-w-[430px] text-lg">{{ t('home.emptyVisitor') }}</p>
    </div>
  </StageHero>
</template>

<style scoped>
.stripe { transform-origin: top; animation: drop 0.9s cubic-bezier(0.2, 0.8, 0.2, 1) backwards; }
@keyframes drop { from { transform: scaleY(0); } }
</style>
