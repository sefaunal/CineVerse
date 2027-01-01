/** İlk istek budur: beni-hatırla çerezi yeni oturum açarsa sayfanın diğer istekleri o oturumu kullanır. */
export default defineNuxtPlugin(async () => {
  const me = useMe()
  try {
    me.value = (await useApi().auth.me()).user
  }
  catch {
    // Backend kapalıysa bunu sayfanın kendi isteği hata sayfasıyla gösterir.
    me.value = null
  }
})
