import { appendResponseHeader, getRequestHeader, type H3Event } from 'h3'
import type {
  Actor, ActorInput, AdminUser, Comment, MovieCard, MovieDetail, MovieInput, MovieQuery, Page, Problem, RegisterInput, Role,
  Term, UserMe, UserStatus,
} from '#shared/types/api'
import { ApiError } from '~/utils/apiError'

type Method = 'GET' | 'POST' | 'PUT' | 'DELETE'
type Query = Record<string, string | number | undefined>

interface RequestOptions {
  query?: Query
  body?: unknown
}

const ROOT = '/api/v1'
const CSRF_COOKIE = 'XSRF-TOKEN'

function cookieValue(name: string): string | null {
  const entry = document.cookie.split('; ').find(cookie => cookie.startsWith(`${name}=`))
  return entry ? decodeURIComponent(entry.slice(name.length + 1)) : null
}

/**
 * On the server: cookies of the browser go to the backend; cookies set by the backend go to the browser and to later
 * requests of the same page.
 */
function serverCookies(event: H3Event) {
  const jar: Map<string, string> = event.context.backendCookies ??= new Map(
    (getRequestHeader(event, 'cookie') ?? '').split('; ').filter(Boolean).map((cookie): [string, string] => {
      const separator = cookie.indexOf('=')
      return [cookie.slice(0, separator), cookie.slice(separator + 1)]
    }))
  return {
    header: () => [...jar].map(([name, value]) => `${name}=${value}`).join('; '),
    store(setCookies: string[]) {
      for (const cookie of setCookies) {
        appendResponseHeader(event, 'set-cookie', cookie)
        const pair = cookie.split(';')[0] ?? ''
        const separator = pair.indexOf('=')
        const name = pair.slice(0, separator)
        const value = pair.slice(separator + 1)
        if (value) {
          jar.set(name, value)
        }
        else {
          jar.delete(name)
        }
      }
    },
  }
}

function queryString(query: Query = {}): string {
  const params = new URLSearchParams()
  for (const [name, value] of Object.entries(query)) {
    if (value !== undefined && value !== '') {
      params.set(name, String(value))
    }
  }
  return params.size ? `?${params}` : ''
}

function multipart(data: unknown, image: File | null): FormData {
  const form = new FormData()
  // Without a type the backend does not recognise the JSON part.
  form.append('data', new Blob([JSON.stringify(data)], { type: 'application/json' }))
  if (image) {
    form.append('image', image)
  }
  return form
}

export function useApi() {
  const event = import.meta.server ? useRequestEvent() : undefined
  const backendUrl = import.meta.server ? useRuntimeConfig().backendUrl : ''
  const me = useState<UserMe | null>('me', () => null)
  const { $i18n } = useNuxtApp()
  const unreachable = (status: number) => new ApiError(status, $i18n.t('errors.unreachable'))

  async function send(url: string, init: RequestInit): Promise<Response> {
    try {
      return await fetch(url, init)
    }
    catch {
      throw unreachable(503)
    }
  }

  async function execute(method: Method, path: string, { query, body }: RequestOptions): Promise<Response> {
    const url = `${backendUrl}${ROOT}${path}${queryString(query)}`
    const headers: Record<string, string> = { 'accept': 'application/json', 'accept-language': $i18n.locale.value }

    if (import.meta.server) {
      const cookies = event && serverCookies(event)
      if (cookies?.header()) {
        headers.cookie = cookies.header()
      }
      const response = await send(url, { method, headers })
      cookies?.store(response.headers.getSetCookie())
      return response
    }
    if (method === 'GET') {
      return send(url, { headers })
    }

    const init: RequestInit = { method, headers }
    if (body instanceof FormData) {
      init.body = body
    }
    else if (body !== undefined) {
      headers['content-type'] = 'application/json'
      init.body = JSON.stringify(body)
    }
    const attempt = async () => {
      if (!cookieValue(CSRF_COOKIE)) {
        await send(`${ROOT}/auth/csrf`, {})
      }
      const token = cookieValue(CSRF_COOKIE) ?? ''
      headers['x-xsrf-token'] = token
      return { token, response: await send(url, init) }
    }
    const first = await attempt()
    // A 403 can also mean "not allowed". Retry only if the token changed meanwhile, for example by a logout in another tab.
    return first.response.status === 403 && cookieValue(CSRF_COOKIE) !== first.token
      ? (await attempt()).response
      : first.response
  }

  async function request<T>(method: Method, path: string, options: RequestOptions = {}): Promise<T> {
    const response = await execute(method, path, options)
    const text = await response.text()
    let body: unknown
    try {
      body = text ? JSON.parse(text) : undefined
    }
    catch {
      body = undefined
    }
    if (!response.ok) {
      if (response.status === 401 && !path.startsWith('/auth/')) {
        me.value = null
      }
      // The proxy answers 502 itself when the backend is down; it knows no languages.
      if (response.status === 502) {
        throw unreachable(502)
      }
      const problem = (typeof body === 'object' && body !== null ? body : {}) as Partial<Problem>
      throw new ApiError(response.status, problem.detail ?? $i18n.t('errors.unexpected'), problem.errors)
    }
    return body as T
  }

  const id = encodeURIComponent
  const terms = (kind: 'genres' | 'languages') => ({
    list: () => request<Term[]>('GET', `/${kind}`),
    create: (name: string) => request<Term>('POST', `/admin/${kind}`, { body: { name } }),
    rename: (termId: string, name: string) => request<Term>('PUT', `/admin/${kind}/${id(termId)}`, { body: { name } }),
    remove: (termId: string) => request<undefined>('DELETE', `/admin/${kind}/${id(termId)}`),
  })

  return {
    auth: {
      me: () => request<{ user: UserMe | null }>('GET', '/auth/me'),
      login: (username: string, password: string, rememberMe: boolean) =>
        request<UserMe>('POST', '/auth/login', { body: { username, password, rememberMe } }),
      register: (input: RegisterInput) => request<UserMe>('POST', '/auth/register', { body: input }),
      logout: () => request<undefined>('POST', '/auth/logout'),
    },
    account: {
      update: (input: { firstName: string, lastName: string, email: string, password: string }) =>
        request<UserMe>('PUT', '/me', { body: input }),
      changePassword: (currentPassword: string, newPassword: string) =>
        request<undefined>('PUT', '/me/password', { body: { currentPassword, newPassword } }),
      changeAvatar: (image: File) => {
        const form = new FormData()
        form.append('image', image)
        return request<UserMe>('PUT', '/me/avatar', { body: form })
      },
      deactivate: (password: string) => request<undefined>('POST', '/me/deactivate', { body: { password } }),
    },
    movies: {
      list: (query: MovieQuery = {}) => request<Page<MovieCard>>('GET', '/movies', { query: { ...query } }),
      random: (exclude?: string) => request<MovieCard>('GET', '/movies/random', { query: { exclude } }),
      get: (movieId: string) => request<MovieDetail>('GET', `/movies/${id(movieId)}`),
      similar: (movieId: string) => request<MovieCard[]>('GET', `/movies/${id(movieId)}/similar`),
      create: (input: MovieInput, image: File | null) =>
        request<MovieDetail>('POST', '/admin/movies', { body: multipart(input, image) }),
      update: (movieId: string, input: MovieInput, image: File | null) =>
        request<MovieDetail>('PUT', `/admin/movies/${id(movieId)}`, { body: multipart(input, image) }),
      remove: (movieId: string) => request<undefined>('DELETE', `/admin/movies/${id(movieId)}`),
    },
    comments: {
      list: (movieId: string, page = 0) =>
        request<Page<Comment>>('GET', `/movies/${id(movieId)}/comments`, { query: { page, size: 20 } }),
      add: (movieId: string, text: string) =>
        request<Comment>('POST', `/movies/${id(movieId)}/comments`, { body: { text } }),
      remove: (commentId: string) => request<undefined>('DELETE', `/comments/${id(commentId)}`),
    },
    actors: {
      list: (query: { q?: string, page?: number, size?: number } = {}) => request<Page<Actor>>('GET', '/actors', { query }),
      get: (actorId: string) => request<Actor>('GET', `/actors/${id(actorId)}`),
      create: (input: ActorInput, image: File | null) =>
        request<Actor>('POST', '/admin/actors', { body: multipart(input, image) }),
      update: (actorId: string, input: ActorInput, image: File | null) =>
        request<Actor>('PUT', `/admin/actors/${id(actorId)}`, { body: multipart(input, image) }),
      remove: (actorId: string) => request<undefined>('DELETE', `/admin/actors/${id(actorId)}`),
    },
    genres: terms('genres'),
    languages: terms('languages'),
    users: {
      list: (query: { q?: string, role?: string, status?: string, page?: number, size?: number }) =>
        request<Page<AdminUser>>('GET', '/admin/users', { query }),
      changeRole: (userId: string, role: Role) =>
        request<AdminUser>('PUT', `/admin/users/${id(userId)}/role`, { body: { role } }),
      changeStatus: (userId: string, status: Extract<UserStatus, 'ACTIVE' | 'BANNED'>) =>
        request<AdminUser>('PUT', `/admin/users/${id(userId)}/status`, { body: { status } }),
    },
  }
}
