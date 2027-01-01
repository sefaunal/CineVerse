<script setup lang="ts">
defineOptions({ inheritAttrs: false })
defineProps<{ label: string, error?: string, hint?: string, multiline?: boolean }>()
const model = defineModel<string>({ required: true })
const id = useId()

// Keeps Vue from overwriting, with its empty model, what was typed or autofilled before the page became interactive.
const typedEarly = import.meta.client && useNuxtApp().isHydrating
  ? (document.getElementById(id) as HTMLInputElement | null)?.value
  : undefined
onMounted(() => {
  if (typedEarly && !model.value) {
    model.value = typedEarly
  }
})
</script>

<template>
  <div>
    <label :for="id" class="mb-1 block font-semibold">{{ label }}</label>
    <component
      :is="multiline ? 'textarea' : 'input'" :id="id" v-bind="$attrs" :value="model" class="field"
      :aria-invalid="error ? 'true' : undefined"
      :aria-describedby="[hint && `${id}-hint`, error && `${id}-error`].filter(Boolean).join(' ') || undefined"
      @input="model = ($event.target as HTMLInputElement).value"
    />
    <p v-if="hint" :id="`${id}-hint`" class="mt-1 text-sm">{{ hint }}</p>
    <FieldError v-if="error" :id="`${id}-error`" :message="error" />
  </div>
</template>
