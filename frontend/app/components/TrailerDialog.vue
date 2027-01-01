<script setup lang="ts">
/** Oynatıcı yalnızca tıklanınca yüklenir; o ana kadar YouTube'a ya da Vimeo'ya hiçbir istek gitmez. */
defineProps<{ embedUrl: string, title: string }>()
const open = defineModel<boolean>('open', { required: true })
const dialog = useTemplateRef('dialog')

watch(open, (value) => {
  if (value) {
    dialog.value?.showModal()
  }
  else {
    dialog.value?.close()
  }
}, { flush: 'post' })
</script>

<template>
  <dialog ref="dialog" :aria-label="`${title}, fragman`" class="m-0 h-dvh w-full bg-ink text-bg" @close="open = false">
    <div v-if="open" class="flex h-full flex-col">
      <div class="flex min-h-0 flex-1 items-center justify-center p-[clamp(0px,2vw,32px)]">
        <iframe
          :src="embedUrl" :title="`${title}, fragman`" class="aspect-video max-h-full w-full max-w-[calc((100dvh-140px)*16/9)] bg-black"
          allow="autoplay; encrypted-media; fullscreen; picture-in-picture"
          referrerpolicy="strict-origin-when-cross-origin"
        />
      </div>
      <div class="gutter flex items-center gap-4 py-3.5">
        <p class="min-w-0 flex-1 truncate font-semibold">{{ title }}, fragman</p>
        <button type="button" class="btn btn-sm btn-line" autofocus @click="open = false">Kapat</button>
      </div>
    </div>
  </dialog>
</template>
