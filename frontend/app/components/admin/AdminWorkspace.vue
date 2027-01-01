<script setup lang="ts">
import type { Theme } from '#shared/types/api'
import { themeVars } from '~/utils/theme'

/** List on the left, editor on the right. On narrow screens the list is hidden while editing. */
const PLAIN: Theme = {
  light: { bg: '#e9e3e0', ink: '#1c0a12', accent: '#c01a27', accentInk: '#ffffff' },
  dark: { bg: '#341822', ink: '#ffeadb', accent: '#ff7a66', accentInk: '#2a0a0c' },
}

const { theme } = defineProps<{ title: string, editing: boolean, editorLabel: string, theme?: Theme | null }>()
const emit = defineEmits<{ close: [] }>()
const editor = useTemplateRef('editor')
defineExpose({ focusEditor: () => nextTick(() => editor.value?.focus()) })
</script>

<template>
  <div class="flex min-h-svh flex-col xl:flex-row">
    <main class="min-w-0 flex-1 px-[clamp(16px,3vw,40px)] py-8" :class="editing && 'max-xl:hidden'">
      <div class="mb-5 flex flex-wrap items-center gap-x-4 gap-y-3">
        <h1 class="display mr-auto text-[56px] leading-none">{{ title }}</h1>
        <slot name="actions" />
      </div>
      <slot />
    </main>
    <section
      v-if="editing" ref="editor" tabindex="-1" :aria-label="editorLabel" :style="themeVars(theme, PLAIN)"
      class="palette bg-bg px-5 py-8 text-ink transition-colors duration-500 outline-none sm:px-7 xl:sticky xl:top-0 xl:h-svh xl:w-[430px] xl:flex-none xl:overflow-y-auto"
    >
      <div class="mx-auto max-w-2xl">
        <button type="button" class="btn btn-sm btn-line mb-6" @click="emit('close')">{{ $t('admin.backToList') }}</button>
        <slot name="editor" />
      </div>
    </section>
  </div>
</template>
