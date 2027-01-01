<script setup lang="ts">
const me = useMe()
const isAdmin = computed(() => me.value?.role === 'ADMIN')
/** Renkler tasarımın beş film dünyasından; katalog dolana kadar perdenin yerini tutar. */
const stripes = ['#f4836a', '#0c3a4e', '#c3e2ea', '#fbd055', '#6f1c38']
</script>

<template>
  <StageHero class="max-lg:pb-(--nav-h)">
    <template #poster>
      <div class="flex h-full" aria-hidden="true">
        <span v-for="(color, index) in stripes" :key="color" class="stripe flex-1" :style="{ background: color, animationDelay: `${index * 70}ms` }" />
      </div>
    </template>
    <div class="gutter pt-8 pb-10 md:pb-20">
      <h1 class="display text-[clamp(4rem,min(11vw,19svh),10.25rem)] leading-[0.84] pb-[0.1em]">Perde birazdan açılıyor</h1>
      <template v-if="isAdmin">
        <p class="mt-3 max-w-[430px] text-lg">Katalog boş. Önce tür ve dil, sonra ilk filmini ekle; bu sayfa afişin renklerine bürünecek.</p>
        <div class="mt-7 flex flex-wrap gap-3">
          <NuxtLink to="/yonetim/filmler?yeni=1" class="btn btn-accent">İlk filmi ekle</NuxtLink>
          <NuxtLink to="/yonetim/turler" class="btn btn-line">Türleri düzenle</NuxtLink>
        </div>
      </template>
      <p v-else class="mt-6 max-w-[430px] text-lg">Katalogda henüz film yok. İlk film eklendiğinde bu sayfa onun renklerine bürünecek.</p>
    </div>
  </StageHero>
</template>

<style scoped>
.stripe { transform-origin: top; animation: drop 0.9s cubic-bezier(0.2, 0.8, 0.2, 1) backwards; }
@keyframes drop { from { transform: scaleY(0); } }
</style>
