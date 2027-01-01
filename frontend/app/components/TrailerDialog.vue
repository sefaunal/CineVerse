<script setup lang="ts">
/** The player loads only after a click; until then nothing is requested from YouTube or Vimeo. */
defineProps<{ embedUrl: string, title: string }>()
const open = defineModel<boolean>('open', { required: true })
const dialog = useTemplateRef('dialog')

const { onClose } = useModal(dialog, open)
</script>

<template>
  <dialog ref="dialog" :aria-label="$t('movie.trailerOf', { title })" class="m-0 h-dvh w-full bg-inverse text-inverse-ink" @close="onClose">
    <div v-if="open" class="flex h-full flex-col">
      <div class="flex min-h-0 flex-1 items-center justify-center p-[clamp(0px,2vw,32px)]">
        <iframe
          :src="embedUrl" :title="$t('movie.trailerOf', { title })" class="aspect-video max-h-full w-full max-w-[calc((100dvh-140px)*16/9)] bg-black"
          allow="autoplay; encrypted-media; fullscreen; picture-in-picture"
          referrerpolicy="strict-origin-when-cross-origin"
        />
      </div>
      <div class="gutter flex items-center gap-4 py-3.5">
        <p class="min-w-0 flex-1 truncate font-semibold">{{ $t('movie.trailerOf', { title }) }}</p>
        <button type="button" class="btn btn-sm btn-line" autofocus @click="open = false">{{ $t('common.close') }}</button>
      </div>
    </div>
  </dialog>
</template>
