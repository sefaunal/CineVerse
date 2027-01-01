export interface Trailer {
  /** Player to embed in the page; without one the address opens in a new tab. */
  embedUrl: string | null
  url: string
}

function youtubeId(url: URL): string | null {
  const host = url.hostname.replace(/^(www|m|music)\./, '')
  const parts = url.pathname.split('/').filter(Boolean)
  let id: string | null | undefined = null
  if (host === 'youtu.be') {
    id = parts[0]
  }
  else if (host === 'youtube.com' || host === 'youtube-nocookie.com') {
    id = parts[0] === 'watch' ? url.searchParams.get('v') : ['embed', 'shorts', 'live', 'v'].includes(parts[0] ?? '') ? parts[1] : null
  }
  return id && /^[\w-]{11}$/.test(id) ? id : null
}

function vimeoPath(url: URL): string | null {
  const host = url.hostname.replace(/^www\./, '')
  if (host !== 'vimeo.com' && host !== 'player.vimeo.com') {
    return null
  }
  const match = /^\/(?:video\/)?(\d+)(?:\/([0-9a-f]+))?\/?$/.exec(url.pathname)
  if (!match) {
    return null
  }
  const hash = match[2] ?? url.searchParams.get('h')
  return match[1] + (hash && /^[0-9a-f]+$/.test(hash) ? `?h=${hash}&` : '?')
}

export function parseTrailer(address: string | null | undefined): Trailer | null {
  let url: URL
  try {
    url = new URL(address ?? '')
  }
  catch {
    return null
  }
  if (url.protocol !== 'https:' && url.protocol !== 'http:') {
    return null
  }
  const youtube = youtubeId(url)
  if (youtube) {
    return { url: url.href, embedUrl: `https://www.youtube-nocookie.com/embed/${youtube}?autoplay=1&rel=0` }
  }
  const vimeo = vimeoPath(url)
  return { url: url.href, embedUrl: vimeo ? `https://player.vimeo.com/video/${vimeo}autoplay=1&dnt=1` : null }
}
