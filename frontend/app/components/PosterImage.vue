<script setup lang="ts">
/** If the image fails to load, a coloured poster with the title stays instead of an empty frame. */
const { src, alt = '', eager = false } = defineProps<{ src: string | null, title: string, alt?: string, eager?: boolean }>()

const failed = ref(false)
watch(() => src, () => { failed.value = false })
const image = useTemplateRef('image')
// An image in the server-rendered page may have failed before Vue was attached.
onMounted(() => {
  if (image.value?.currentSrc && image.value.complete && image.value.naturalWidth === 0) {
    failed.value = true
  }
})
</script>

<template>
  <img
    v-if="src && !failed" ref="image" :src="src" :alt="alt" :loading="eager ? 'eager' : 'lazy'"
    :fetchpriority="eager ? 'high' : undefined" decoding="async" class="size-full object-cover" @error="failed = true"
  >
  <span v-else class="display flex size-full items-start bg-accent p-3 text-left text-2xl leading-[0.9] text-accent-ink" :aria-hidden="!alt">
    {{ title }}
  </span>
</template>
