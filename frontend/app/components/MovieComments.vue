<script setup lang="ts">
import type { Comment, Page } from '#shared/types/api'
import { readDraft, saveDraft } from '~/utils/commentDraft'

const { t } = useI18n()
const { formatCount, formatDate } = useFormat()
const MAX_LENGTH = 1200
const { movieId, initial } = defineProps<{ movieId: string, initial: Page<Comment> }>()

const api = useApi()
const me = useMe()
const route = useRoute()
const comments = ref([...initial.items])
const total = ref(initial.totalItems)
const nextPage = ref(1)
const text = ref('')
const { notice, notify, clearNotice } = useNotice()
const remaining = computed(() => MAX_LENGTH - text.value.length)
const canDelete = (comment: Comment) => me.value?.role === 'ADMIN' || me.value?.id === comment.author.id

// A comment survives a session that ends while writing: the draft returns after login.
onMounted(() => { text.value ||= readDraft(movieId) })
watch(text, value => saveDraft(movieId, value))

const { blocked, message, errors, submit } = useForm()
const more = useForm()
const removal = useForm()
const doomed = ref<Comment | null>(null)
const confirming = computed({ get: () => doomed.value !== null, set: (open) => { if (!open) doomed.value = null } })

async function share() {
  clearNotice()
  const comment = await submit(() => api.comments.add(movieId, text.value))
  if (comment) {
    comments.value.unshift(comment)
    total.value++
    text.value = ''
    notify(() => t('comments.posted'))
  }
}

async function loadMore() {
  const page = await more.submit(() => api.comments.list(movieId, nextPage.value))
  if (page) {
    // Comments added meanwhile shift the pages; the same one must not appear twice.
    const known = new Set(comments.value.map(comment => comment.id))
    comments.value.push(...page.items.filter(comment => !known.has(comment.id)))
    total.value = page.totalItems
    nextPage.value++
  }
}

async function remove() {
  const comment = doomed.value
  if (!comment) {
    return
  }
  const done = await removal.submit(async () => {
    await api.comments.remove(comment.id)
    return true
  })
  if (done) {
    comments.value = comments.value.filter(item => item.id !== comment.id)
    total.value--
    doomed.value = null
    notify(() => t('comments.deleted'))
  }
}
</script>

<template>
  <section aria-labelledby="comments-title" class="gutter grid gap-x-[clamp(32px,6vw,96px)] gap-y-12 bg-inverse py-18 text-inverse-ink md:grid-cols-2">
    <div>
      <h2 id="comments-title" class="display mb-5 text-[clamp(3rem,6vw,5.25rem)] leading-[0.9]">{{ t('comments.heading') }}</h2>
      <form v-if="me" method="post" novalidate @submit.prevent="share">
        <label for="comment" class="mb-2 block font-semibold">{{ t('comments.label') }}</label>
        <textarea
          id="comment" v-model="text" rows="4" :maxlength="MAX_LENGTH" aria-describedby="comment-help"
          class="w-full resize-y rounded-[14px] bg-bg p-4 text-ink"
        />
        <FieldError v-if="errors.text" :message="errors.text" />
        <FormMessage v-else :message="message" />
        <div class="mt-3 flex flex-wrap items-center gap-4">
          <button type="submit" class="btn bg-inverse-accent text-inverse-accent-ink" :disabled="blocked || !text.trim()">{{ t('comments.submit') }}</button>
          <span id="comment-help">{{ t('comments.remaining', { count: formatCount(remaining) }, remaining) }}</span>
        </div>
      </form>
      <template v-else>
        <p role="status" class="mb-5 max-w-sm text-lg">
          {{ text ? t('comments.draftKept') : t('comments.loginFirst') }}
        </p>
        <NuxtLink :to="{ path: '/login', query: { next: route.fullPath } }" class="btn bg-inverse-accent text-inverse-accent-ink">{{ t('nav.login') }}</NuxtLink>
      </template>
      <p role="status" class="mt-3 font-semibold">{{ notice }}</p>
    </div>

    <div>
      <p v-if="!comments.length" class="text-xl">{{ t('comments.empty') }}</p>
      <ul v-else class="flex flex-col gap-7">
        <li v-for="comment in comments" :key="comment.id">
          <article>
            <p class="text-[21px] leading-snug whitespace-pre-line">{{ comment.text }}</p>
            <div class="mt-2 flex flex-wrap items-center gap-x-4">
              <p class="font-semibold">{{ t('comments.byline', { author: comment.author.username, date: formatDate(comment.createdAt) }) }}</p>
              <button
                v-if="canDelete(comment)" type="button" class="min-h-11 font-semibold underline underline-offset-3"
                :aria-label="t('comments.deleteBy', { author: comment.author.username })" @click="doomed = comment"
              >{{ t('common.delete') }}</button>
            </div>
          </article>
        </li>
      </ul>
      <button v-if="comments.length < total" type="button" class="btn btn-sm btn-line mt-8" :disabled="more.pending.value" @click="loadMore">
        {{ t('comments.more') }}
      </button>
      <FormMessage class="mt-3" :message="more.message.value" />
    </div>

    <ConfirmDialog
      v-model:open="confirming" :title="t('comments.confirmTitle')" :action="t('comments.confirmAction')"
      :pending="removal.pending.value" :error="removal.message.value" @confirm="remove"
    >
      <p>{{ t('common.irreversible') }}</p>
    </ConfirmDialog>
  </section>
</template>
