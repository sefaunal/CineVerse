<script setup lang="ts">
import type { Comment, Page } from '#shared/types/api'
import { readDraft, saveDraft } from '~/utils/commentDraft'
import { formatCount, formatDate } from '~/utils/format'

const MAX_LENGTH = 1200
const { movieId, initial } = defineProps<{ movieId: string, initial: Page<Comment> }>()

const api = useApi()
const me = useMe()
const route = useRoute()
const comments = ref([...initial.items])
const total = ref(initial.totalItems)
const nextPage = ref(1)
const text = ref('')
const notice = ref('')
const remaining = computed(() => MAX_LENGTH - text.value.length)
const canDelete = (comment: Comment) => me.value?.role === 'ADMIN' || me.value?.id === comment.author.id

// Oturum yazarken kapanırsa yorum kaybolmasın: taslak girişten sonra geri gelir.
onMounted(() => { text.value ||= readDraft(movieId) })
watch(text, value => saveDraft(movieId, value))

const { blocked, message, errors, submit } = useForm()
const more = useForm()
const removal = useForm()
const doomed = ref<Comment | null>(null)
const confirming = computed({ get: () => doomed.value !== null, set: (open) => { if (!open) doomed.value = null } })

async function share() {
  notice.value = ''
  const comment = await submit(() => api.comments.add(movieId, text.value))
  if (comment) {
    comments.value.unshift(comment)
    total.value++
    text.value = ''
    notice.value = 'Yorumun paylaşıldı.'
  }
}

async function loadMore() {
  const page = await more.submit(() => api.comments.list(movieId, nextPage.value))
  if (page) {
    // Bu arada eklenen yorumlar sayfaları kaydırır; aynı yorum iki kez görünmesin.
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
    notice.value = 'Yorum silindi.'
  }
}
</script>

<template>
  <section aria-labelledby="comments-title" class="gutter grid gap-x-[clamp(32px,6vw,96px)] gap-y-12 bg-ink py-18 text-bg md:grid-cols-2">
    <div>
      <h2 id="comments-title" class="display mb-5 text-[clamp(3rem,6vw,5.25rem)] leading-[0.9]">Sen ne düşündün?</h2>
      <form v-if="me" method="post" novalidate @submit.prevent="share">
        <label for="comment" class="mb-2 block font-semibold">Yorumun</label>
        <textarea
          id="comment" v-model="text" rows="4" :maxlength="MAX_LENGTH" aria-describedby="comment-help"
          class="w-full resize-y rounded-[14px] bg-bg p-4 text-ink"
        />
        <FieldError v-if="errors.text" :message="errors.text" />
        <FormMessage v-else :message="message" />
        <div class="mt-3 flex flex-wrap items-center gap-4">
          <button type="submit" class="btn bg-accent-inverse text-accent-inverse-ink" :disabled="blocked || !text.trim()">Yorumu paylaş</button>
          <span id="comment-help">{{ formatCount(remaining) }} karakter kaldı</span>
        </div>
      </form>
      <template v-else>
        <p role="status" class="mb-5 max-w-sm text-lg">
          {{ text ? 'Yorumun saklandı ama paylaşılmadı. Giriş yapınca kaldığın yerden paylaşabilirsin.' : 'Yorum yazmak için hesabınla giriş yap.' }}
        </p>
        <NuxtLink :to="{ path: '/giris', query: { donus: route.fullPath } }" class="btn bg-accent-inverse text-accent-inverse-ink">Giriş yap</NuxtLink>
      </template>
      <p role="status" class="mt-3 font-semibold">{{ notice }}</p>
    </div>

    <div>
      <p v-if="!comments.length" class="text-xl">Henüz yorum yok. İlk yorumu sen yaz.</p>
      <ul v-else class="flex flex-col gap-7">
        <li v-for="comment in comments" :key="comment.id">
          <article>
            <p class="text-[21px] leading-snug whitespace-pre-line">{{ comment.text }}</p>
            <div class="mt-2 flex flex-wrap items-center gap-x-4">
              <p class="font-semibold">{{ comment.author.username }}, {{ formatDate(comment.createdAt) }}</p>
              <button
                v-if="canDelete(comment)" type="button" class="min-h-11 font-semibold underline underline-offset-3"
                :aria-label="`Sil: ${comment.author.username} kullanıcısının yazdığı`" @click="doomed = comment"
              >Sil</button>
            </div>
          </article>
        </li>
      </ul>
      <button v-if="comments.length < total" type="button" class="btn btn-sm btn-line mt-8" :disabled="more.pending.value" @click="loadMore">
        Daha fazla yorum
      </button>
      <FormMessage class="mt-3" :message="more.message.value" />
    </div>

    <ConfirmDialog
      v-model:open="confirming" title="Yorum silinsin mi?" action="Yorumu sil"
      :pending="removal.pending.value" :error="removal.message.value" @confirm="remove"
    >
      <p>Bu işlem geri alınamaz.</p>
    </ConfirmDialog>
  </section>
</template>
