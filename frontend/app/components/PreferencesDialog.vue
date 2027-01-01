<script setup lang="ts">
import type { Appearance } from '~/composables/useAppearance'

/** Language and appearance: a card under the header on wide screens, a sheet from the bottom on phones. */
const LANGUAGES = ['tr', 'en'] as const
const APPEARANCES: (Appearance | null)[] = [null, 'light', 'dark']

const { t, locale, setLocale } = useI18n()
const appearance = useAppearance()
const open = usePreferencesOpen()
const dialog = useTemplateRef('dialog')
const titleId = useId()
const { onClose } = useModal(dialog, open)
</script>

<template>
  <dialog
    ref="dialog" :aria-labelledby="titleId"
    class="fixed inset-x-3 top-auto bottom-3 m-0 w-auto rounded-3xl bg-raised p-6 text-raised-ink shadow-[0_0_0_1px_var(--line)] backdrop:bg-black/40 sm:inset-x-auto sm:top-20 sm:right-4 sm:bottom-auto sm:w-[380px] lg:right-10"
    @close="onClose" @click.self="open = false"
  >
    <div v-if="open">
      <div class="flex items-center justify-between gap-4">
        <h2 :id="titleId" class="display text-3xl leading-none">{{ t('preferences.title') }}</h2>
        <button type="button" class="btn btn-sm btn-line" @click="open = false">{{ t('common.close') }}</button>
      </div>

      <fieldset class="mt-5">
        <legend class="mb-2 font-semibold">{{ t('preferences.language') }}</legend>
        <div class="grid grid-cols-2 gap-2">
          <label v-for="code in LANGUAGES" :key="code" class="option" :lang="code">
            <input type="radio" name="language" :value="code" :checked="code === locale" class="sr-only" @change="setLocale(code)">
            {{ t(`preferences.${code}`) }}
          </label>
        </div>
      </fieldset>

      <fieldset class="mt-5">
        <legend class="mb-2 font-semibold">{{ t('preferences.appearance') }}</legend>
        <div class="grid grid-cols-3 gap-2">
          <label v-for="mode in APPEARANCES" :key="mode ?? 'system'" class="option flex-col py-3">
            <input type="radio" name="appearance" :value="mode ?? 'system'" :checked="mode === appearance" class="sr-only" @change="appearance = mode">
            <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <template v-if="mode === 'light'"><circle cx="12" cy="12" r="4.5" /><path d="M12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.4 1.400M17.6 17.600L19 19M19 5l-1.4 1.400M6.4 17.600L5 19" /></template>
              <path v-else-if="mode === 'dark'" d="M20 14.500A8.5 8.5 0 0 1 9.5 4 8.5 8.5 0 1 0 20 14.500z" />
              <path v-else d="M3 5h18v11H3zM8 20h8M12 16v4" />
            </svg>
            {{ t(`preferences.${mode ?? 'system'}`) }}
          </label>
        </div>
        <p class="mt-2.5 text-sm">{{ t('preferences.systemHint') }}</p>
      </fieldset>
    </div>
  </dialog>
</template>

<style scoped>
.option {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  min-height: 48px;
  border: 2px solid var(--line);
  border-radius: 14px;
  font-weight: 600;
  cursor: pointer;
}
.option:hover { border-color: currentColor; }
.option:has(:checked) { background: var(--raised-ink); border-color: var(--raised-ink); color: var(--raised); }
.option:has(:focus-visible) { outline: 3px solid var(--raised-ink); outline-offset: 3px; }
</style>
