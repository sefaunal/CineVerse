<template>
  <div class="flex min-h-svh flex-col max-lg:pb-(--nav-h)">
    <SiteHeader class="bg-night text-cream [--bg:var(--color-night)] [--ink:var(--color-cream)]" />
    <main class="flex flex-1 flex-col"><slot /></main>
    <BottomNav />
  </div>
</template>
