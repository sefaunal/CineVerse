import type { Ref } from 'vue'

/** Ties `open` to a native <dialog>. */
export function useModal(dialog: Readonly<Ref<HTMLDialogElement | null>>, open: Ref<boolean>) {
  watch(open, value => (value ? dialog.value?.showModal() : dialog.value?.close()), { flush: 'post' })

  return {
    /** The close event arrives late; it must not close a dialog that was opened again in the meantime. */
    onClose: () => { open.value = dialog.value?.open ?? false },
  }
}
