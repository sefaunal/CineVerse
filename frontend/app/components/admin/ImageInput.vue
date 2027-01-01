<script setup lang="ts">
/** Dosya seçici ve seçilen görselin kaydetmeden önceki önizlemesi. */
const { currentUrl } = defineProps<{ label: string, currentUrl: string | null, error?: string, shape: string }>()
const file = defineModel<File | null>({ required: true })
const input = useTemplateRef('input')
const previewUrl = ref<string | null>(null)
const errorId = useId()

watch(file, (value) => {
  if (previewUrl.value) {
    URL.revokeObjectURL(previewUrl.value)
  }
  previewUrl.value = value ? URL.createObjectURL(value) : null
  if (!value && input.value) {
    input.value.value = ''
  }
})
onBeforeUnmount(() => {
  if (previewUrl.value) {
    URL.revokeObjectURL(previewUrl.value)
  }
})
const shown = computed(() => previewUrl.value ?? currentUrl)
</script>

<template>
  <div class="flex flex-wrap items-end gap-5">
    <div class="w-[190px] overflow-hidden rounded-xl bg-white" :class="shape">
      <img v-if="shown" :src="shown" :alt="previewUrl ? 'Seçilen görselin önizlemesi' : 'Kayıtlı görsel'" class="size-full object-cover">
      <span v-else class="grid size-full place-items-center p-4 text-center font-semibold text-night">Görsel seçilmedi</span>
    </div>
    <div class="min-w-0 flex-1 basis-40">
      <label class="btn btn-sm btn-line has-focus-visible:outline-3 has-focus-visible:outline-offset-3">
        {{ label }}
        <input
          ref="input" type="file" accept="image/jpeg,image/png" class="sr-only" :aria-invalid="error ? 'true' : undefined"
          :aria-describedby="error ? errorId : undefined"
          @change="file = ($event.target as HTMLInputElement).files?.[0] ?? null"
        >
      </label>
      <button v-if="file" type="button" class="mt-1 block min-h-11 font-semibold underline underline-offset-3" @click="file = null">Seçimi kaldır</button>
      <p class="mt-2 text-sm">JPEG ya da PNG, en çok 15 MB</p>
      <FieldError v-if="error" :id="errorId" :message="error" />
    </div>
  </div>
</template>
