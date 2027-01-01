<!-- Solda dev başlık, sağda ekran boyu afiş. Zemin sayfanın rengi; afişin üstüne hiçbir şey binmez.
     Dik tablette sütun çok uzundur; afiş kırpılmasın diye kendi oranında kalır, altı zemin rengi olur. -->
<template>
  <section class="relative flex flex-col bg-bg text-ink md:min-h-svh md:pt-24 md:pr-(--poster-w)">
    <div class="relative h-[min(150vw,58svh)] shrink-0 overflow-hidden md:absolute md:inset-y-0 md:right-0 md:h-auto md:w-(--poster-w) md:portrait:bottom-auto md:portrait:aspect-2/3">
      <slot name="poster" />
    </div>
    <div class="flex flex-1 flex-col md:justify-end"><slot /></div>
  </section>
</template>
