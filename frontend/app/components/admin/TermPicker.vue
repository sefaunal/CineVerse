<script setup lang="ts">
import type { Term } from '#shared/types/api'

defineProps<{ legend: string, terms: Term[], error?: string, emptyText: string }>()
const model = defineModel<string[]>({ required: true })
</script>

<template>
  <fieldset>
    <legend class="mb-1.5 font-semibold">{{ legend }}</legend>
    <p v-if="!terms.length">{{ emptyText }}</p>
    <div class="flex flex-wrap gap-2">
      <label
        v-for="term in terms" :key="term.id"
        class="chip border-2 border-current has-checked:border-ink has-checked:bg-ink has-checked:text-bg has-focus-visible:outline-3 has-focus-visible:outline-offset-3"
      >
        <input v-model="model" type="checkbox" :value="term.id" class="sr-only">{{ term.name }}
      </label>
    </div>
    <FieldError v-if="error" :message="error" />
  </fieldset>
</template>
