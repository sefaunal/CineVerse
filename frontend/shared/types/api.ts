/** Request and response shapes from docs/api.md. */

export interface Page<T> {
  items: T[]
  page: number
  size: number
  totalItems: number
  totalPages: number
}

export interface Palette {
  bg: string
  ink: string
  accent: string
  accentInk: string
}

export interface Theme {
  light: Palette
  dark: Palette
}

export interface Term {
  id: string
  name: string
}

export type Gender = 'FEMALE' | 'MALE' | 'OTHER'

export interface Actor {
  id: string
  name: string
  gender: Gender
  photoUrl: string | null
  photoThumbUrl: string | null
}

export interface MovieCard {
  id: string
  title: string
  description: string
  releaseDate: string
  rating: number
  posterUrl: string
  /** At most 480 pixels wide, for lists and rails */
  posterThumbUrl: string
  theme: Theme
  genres: Term[]
  languages: Term[]
}

export interface MovieDetail extends MovieCard {
  trailerUrl: string | null
  actors: Actor[]
}

export interface Comment {
  id: string
  text: string
  createdAt: string
  author: { id: string, username: string, avatarUrl: string | null }
}

export type Role = 'USER' | 'ADMIN'
export type UserStatus = 'ACTIVE' | 'BANNED' | 'DEACTIVATED'

export interface UserMe {
  id: string
  firstName: string
  lastName: string
  username: string
  email: string
  role: Role
  avatarUrl: string | null
  createdAt: string
}

export interface AdminUser extends UserMe {
  status: UserStatus
}

export interface Problem {
  type: string
  title: string
  status: number
  detail?: string
  errors?: Record<string, string>
}

export type MovieSort = 'newest' | 'release' | 'rating' | 'title'

export interface MovieQuery {
  q?: string
  genreId?: string
  actorId?: string
  page?: number
  size?: number
  sort?: MovieSort
}

export interface MovieInput {
  title: string
  description: string
  releaseDate: string
  rating: number | null
  trailerUrl: string | null
  genreIds: string[]
  languageIds: string[]
  actorIds: string[]
}

export interface ActorInput {
  name: string
  gender: Gender
}

export interface RegisterInput {
  firstName: string
  lastName: string
  username: string
  email: string
  password: string
}
