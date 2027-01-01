<!-- Film ve oyuncu sahneleri: başlık çubuğu sahnenin üstünde durur, afiş sayfanın en üstünden başlar.
     Telefonda afiş bütün genişliği kaplar; gezinme alt menüdedir. -->
<template>
  <div class="relative min-h-svh">
    <SiteHeader over-poster class="absolute inset-x-0 top-0 z-10 max-md:hidden" />
    <main><slot /></main>
    <BottomNav />
  </div>
</template>
