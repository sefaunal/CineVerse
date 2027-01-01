<template>
  <div class="flex min-h-svh flex-col max-xl:pb-(--nav-h)">
    <SiteHeader class="band" />
    <main class="flex flex-1 flex-col"><slot /></main>
    <BottomNav />
  </div>
</template>
