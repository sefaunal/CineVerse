<script setup lang="ts">
/** Confirmation for actions that cannot be undone. Esc and Cancel close it, and focus returns to the button that opened it. */
const { pending = false, error = '' } = defineProps<{ title: string, action: string, pending?: boolean, error?: string }>()
const open = defineModel<boolean>('open', { required: true })
const emit = defineEmits<{ confirm: [] }>()
const dialog = useTemplateRef('dialog')
const titleId = useId()

const { onClose } = useModal(dialog, open)
</script>

<template>
  <dialog
    ref="dialog" :aria-labelledby="titleId" role="alertdialog"
    class="m-auto w-[min(92vw,460px)] rounded-2xl bg-raised p-7 text-raised-ink backdrop:bg-black/60" @close="onClose"
  >
    <h2 :id="titleId" class="display text-4xl leading-none">{{ title }}</h2>
    <div class="mt-3"><slot /></div>
    <FormMessage class="mt-3" :message="error" />
    <div class="mt-6 flex flex-wrap gap-3">
      <button type="button" class="btn btn-danger" :disabled="pending" @click="emit('confirm')">{{ action }}</button>
      <button type="button" class="btn btn-line" autofocus @click="open = false">{{ $t('common.cancel') }}</button>
    </div>
  </dialog>
</template>
