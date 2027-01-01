/**
 * Yalnızca uygulamanın kendi ürettiği betikler CSP anahtarı alır. Anahtar, etiketler metne dönüşmeden önce yapının
 * üzerine yazılır: hazır HTML içinde "<script" aramak, film açıklamasına yazılmış sahte bir betiği de yetkilendirirdi.
 */
export default defineNuxtPlugin({
  enforce: 'pre',
  setup() {
    const nonce = useRequestEvent()?.context.cspNonce as string | undefined
    injectHead().hooks?.hook('tags:afterResolve', ({ tags }) => {
      for (const tag of tags) {
        if (tag.tag === 'script' && nonce) {
          tag.props.nonce = nonce
        }
        // Unhead öznitelikte yalnızca tırnağı kaçırır; açıklama ve başlık gibi metinlerde < > & da kaçırılır.
        if (tag.tag === 'meta' && typeof tag.props.content === 'string') {
          tag.props.content = tag.props.content.replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
        }
      }
    })
  },
})
