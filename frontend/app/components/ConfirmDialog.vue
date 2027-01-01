<script setup lang="ts">
/** Geri alınamayan işlemler için onay. Esc ve Vazgeç kapatır; odak açan düğmeye döner. */
const { pending = false, error = '' } = defineProps<{ title: string, action: string, pending?: boolean, error?: string }>()
const open = defineModel<boolean>('open', { required: true })
const emit = defineEmits<{ confirm: [] }>()
const dialog = useTemplateRef('dialog')
const titleId = useId()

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
  <dialog
    ref="dialog" :aria-labelledby="titleId" role="alertdialog"
    class="m-auto w-[min(92vw,460px)] rounded-2xl bg-white p-7 text-night backdrop:bg-night/70" @close="open = false"
  >
    <h2 :id="titleId" class="display text-4xl leading-none">{{ title }}</h2>
    <div class="mt-3"><slot /></div>
    <FormMessage class="mt-3" :message="error" />
    <div class="mt-6 flex flex-wrap gap-3">
      <button type="button" class="btn btn-danger" :disabled="pending" @click="emit('confirm')">{{ action }}</button>
      <button type="button" class="btn btn-line" autofocus @click="open = false">Vazgeç</button>
    </div>
  </dialog>
</template>
