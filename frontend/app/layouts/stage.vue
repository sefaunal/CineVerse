<!-- Movie and actor pages: the header floats above the stage and the poster starts at the very top of the page.
     On phones the poster takes the full width, navigation sits in the bottom menu and only the preferences float. -->
<template>
  <div class="relative min-h-svh">
    <SiteHeader over-poster class="absolute inset-x-0 top-0 z-10 max-md:hidden" />
    <PreferencesButton class="absolute top-3 right-3 z-10 bg-pill text-pill-ink md:hidden" />
    <main><slot /></main>
    <BottomNav />
  </div>
</template>
