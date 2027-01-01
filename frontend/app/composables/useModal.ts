import type { Ref } from 'vue'

/** `open` değerini yerleşik <dialog> penceresine bağlar. */
export function useModal(dialog: Readonly<Ref<HTMLDialogElement | null>>, open: Ref<boolean>) {
  watch(open, value => (value ? dialog.value?.showModal() : dialog.value?.close()), { flush: 'post' })

  return {
    /** close olayı gecikmeli gelir; pencere o arada yeniden açıldıysa onu kapatmamalı. */
    onClose: () => { open.value = dialog.value?.open ?? false },
  }
}
