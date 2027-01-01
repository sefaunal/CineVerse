/**
 * Gives the CSP nonce only to scripts the application creates itself. It is set on the tags before they become text:
 * searching finished HTML for "<script" would also authorise a fake script written into a movie description.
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
        // Unhead only escapes quotes in attributes; texts such as titles and descriptions also need < > & escaped.
        if (tag.tag === 'meta' && typeof tag.props.content === 'string') {
          tag.props.content = tag.props.content.replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
        }
      }
    })
  },
})
