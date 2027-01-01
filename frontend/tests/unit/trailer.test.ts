import { describe, expect, it } from 'vitest'
import { parseTrailer } from '../../app/utils/trailer'

const ID = 'dQw4w9WgXcQ'

describe('parseTrailer', () => {
  it.each([
    `https://www.youtube.com/watch?v=${ID}`, `https://youtube.com/watch?t=10&v=${ID}`, `https://m.youtube.com/watch?v=${ID}`,
    `https://youtu.be/${ID}?si=abc`, `https://www.youtube.com/embed/${ID}`, `https://www.youtube.com/shorts/${ID}`,
    `https://www.youtube-nocookie.com/embed/${ID}`,
  ])('embeds %s without cookies', (address) => {
    const trailer = parseTrailer(address)
    expect(new URL(trailer!.embedUrl!).origin).toBe('https://www.youtube-nocookie.com')
    expect(new URL(trailer!.embedUrl!).pathname).toBe(`/embed/${ID}`)
  })

  it('embeds Vimeo, private links included', () => {
    expect(parseTrailer('https://vimeo.com/76979871')!.embedUrl).toMatch(/^https:\/\/player\.vimeo\.com\/video\/76979871\?/)
    const hidden = new URL(parseTrailer('https://vimeo.com/76979871/abc123def0')!.embedUrl!)
    expect(hidden.pathname).toBe('/video/76979871')
    expect(hidden.searchParams.get('h')).toBe('abc123def0')
  })

  it.each([
    'https://video.example.com/x', `https://youtube.com.evil.example/watch?v=${ID}`, `https://evil.example/youtube.com/watch?v=${ID}`,
    `https://youtube.com@evil.example/watch?v=${ID}`, 'https://www.youtube.com/watch?v=short', 'https://www.youtube.com/watch?v=dQw4w9WgXc%22',
    'https://www.youtube.com/@channel', 'https://vimeo.com/channels/staffpicks',
  ])('only links to %s', (address) => {
    expect(parseTrailer(address)).toEqual({ url: new URL(address).href, embedUrl: null })
  })

  it.each([null, undefined, '', 'trailer', 'javascript:alert(1)', 'data:text/html,x', 'ftp://example.com/x'])('ignores %j', (address) => {
    expect(parseTrailer(address)).toBeNull()
  })
})
