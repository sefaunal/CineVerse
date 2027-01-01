import type { APIRequestContext, APIResponse } from '@playwright/test'
import type { Actor, Comment, MovieDetail, MovieInput, Term, UserMe } from '../../../shared/types/api'
import { expect } from '@playwright/test'
import { CREAM, png, RED } from './png'

const ROOT = '/api/v1'

/** A short word that collides neither with other tests nor with earlier runs. */
export const unique = () => `q${Date.now().toString(36)}${Math.random().toString(36).slice(2, 6)}`

interface FilePart { name: string, mimeType: string, buffer: Buffer }
export const file = (buffer: Buffer, name = 'image.png'): FilePart => ({ name, mimeType: 'image/png', buffer })

/** Reads the CSRF token from the cookie and sends it as a header, as the browser does. */
export class Api {
  constructor(private readonly context: APIRequestContext) {}

  async send(method: 'POST' | 'PUT' | 'DELETE', path: string, body: { data?: unknown, multipart?: Record<string, FilePart> } = {}): Promise<APIResponse> {
    const token = await this.csrfToken()
    return this.context.fetch(`${ROOT}${path}`, { method, headers: { 'X-XSRF-TOKEN': token }, ...body })
  }

  private async csrfToken(): Promise<string> {
    const read = async () => (await this.context.storageState()).cookies.find(cookie => cookie.name === 'XSRF-TOKEN')?.value
    const existing = await read()
    if (existing) {
      return existing
    }
    await this.context.get(`${ROOT}/auth/csrf`)
    return (await read())!
  }

  async get<T>(path: string): Promise<T> {
    const response = await this.context.get(`${ROOT}${path}`)
    expect(response.status(), `GET ${path}`).toBe(200)
    return response.json() as Promise<T>
  }

  async login(username: string, password: string): Promise<UserMe> {
    const response = await this.send('POST', '/auth/login', { data: { username, password, rememberMe: false } })
    expect(response.status(), await response.text()).toBe(200)
    return response.json() as Promise<UserMe>
  }

  async comment(movieId: string, text: string): Promise<Comment> {
    const response = await this.send('POST', `/movies/${movieId}/comments`, { data: { text } })
    expect(response.status(), await response.text()).toBe(201)
    return response.json() as Promise<Comment>
  }
}

/** Adds records as the administrator and deletes them at the end of the test. */
export class Catalog {
  /** Paths to delete, in order of creation. */
  private readonly created: string[] = []

  constructor(readonly api: Api) {}

  private async create<T extends { id: string }>(kind: string, body: Parameters<Api['send']>[2]): Promise<T> {
    const response = await this.api.send('POST', `/admin/${kind}`, body)
    expect(response.status(), await response.text()).toBe(201)
    const record = await response.json() as T
    this.created.push(`/admin/${kind}/${record.id}`)
    return record
  }

  genre = (name = `Genre ${unique()}`) => this.create<Term>('genres', { data: { name } })
  language = (name = `Language ${unique()}`) => this.create<Term>('languages', { data: { name } })

  private static form(data: unknown, image?: Buffer) {
    const json = { name: 'blob', mimeType: 'application/json', buffer: Buffer.from(JSON.stringify(data)) }
    return { multipart: { data: json, ...(image && { image: file(image) }) } }
  }

  actor = (name = `Actor ${unique()}`, image?: Buffer) =>
    this.create<Actor>('actors', Catalog.form({ name, gender: 'FEMALE' }, image))

  async movie(input: Partial<MovieInput> = {}, image = png(RED, CREAM)): Promise<MovieDetail> {
    return this.create<MovieDetail>('movies', Catalog.form({
      title: `Film ${unique()}`,
      description: 'A short description.',
      releaseDate: '2020-05-17',
      rating: 7.5,
      trailerUrl: null,
      actorIds: [],
      ...input,
      genreIds: input.genreIds ?? [(await this.genre()).id],
      languageIds: input.languageIds ?? [(await this.language()).id],
    }, image))
  }

  /** Records added through the interface are deleted as well. */
  async adopt(kind: 'movies' | 'actors' | 'genres' | 'languages', name: string): Promise<void> {
    const found = kind === 'movies' || kind === 'actors'
      ? (await this.api.get<{ items: { id: string, name?: string, title?: string }[] }>(`/${kind}?q=${encodeURIComponent(name)}`)).items
      : await this.api.get<{ id: string, name?: string, title?: string }[]>(`/${kind}`)
    const record = found.find(item => (item.title ?? item.name) === name)
    if (record) {
      this.created.push(`/admin/${kind}/${record.id}`)
    }
  }

  /** Movies go first; an actor, genre or language in use cannot be deleted. */
  async cleanUp(): Promise<void> {
    const movies = this.created.filter(path => path.startsWith('/admin/movies/'))
    const rest = this.created.filter(path => !path.startsWith('/admin/movies/'))
    for (const path of [...movies, ...rest]) {
      const response = await this.api.send('DELETE', path)
      // 404: the test deleted it itself.
      expect([204, 404], `DELETE ${path}`).toContain(response.status())
    }
  }
}
