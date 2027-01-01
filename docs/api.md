# CineVerse contract

The backend, the frontend and the tests are written against this document. When behaviour changes, this document changes first.

## Language policy

- Everything in the repository is in English: identifiers, comments, routes, log messages, test names, configuration, documentation.
- Turkish appears only in translation files (frontend `tr` locale, backend `messages_tr.properties`) and in test data that exercises Turkish text handling.

## Architecture

```
browser ──> frontend (Nuxt, the only published port)
              ├── /api/**   ──proxy──> backend (Spring Boot, :8080)
              └── /media/** ──proxy──> backend
backend ──> mongo
backend ──> /data/images   (host folder, bind mount)
```

- Everything is same-origin; CORS stays off.
- During SSR, Nuxt forwards the incoming cookies and the chosen language to the backend.

## Environment variables (backend)

| Variable | Description |
|---|---|
| `SPRING_MONGODB_URI` | MongoDB connection, database name `CineVerse` |
| `CINEVERSE_DATA_DIR` | Root of stored files. `/data` in the container, images under `/data/images` |
| `CINEVERSE_REMEMBER_ME_KEY` | Required, at least 32 characters. The application refuses to start without it |
| `CINEVERSE_COOKIE_SECURE` | `true` behind HTTPS. Defaults to `false` |
| `CINEVERSE_ADMIN_USERNAME`, `_EMAIL`, `_PASSWORD` | When all three are set and no ADMIN exists, the first administrator is created |

## General rules

- Root: `/api/v1`. JSON with camelCase fields. Ids are strings.
- Paged response: `{ "items": [], "page": 0, "size": 20, "totalItems": 0, "totalPages": 0 }`. `page` starts at 0; negative is 400. `size` defaults to 20; outside 1-100 is 400.
- Errors: RFC 9457 `application/problem+json` (`type`, `title`, `status`, `detail`). Validation errors are 400 and add `errors: { "field": "message" }`. Internal details (exception names, stack traces) never leak.
- Message language: `title`, `detail` and `errors` follow `Accept-Language`. Supported: `en` (default) and `tr`. Anything else falls back to English. The response carries `Content-Language` and `Vary: Accept-Language`. The language never changes the status, field names or data.
- 401 no session, 403 not allowed or missing CSRF token, 404 not found, 409 conflict, 413 file too large, 415 unsupported image type, 429 too many attempts, 503 image processing or password checking queue full (with `Retry-After`).
- Ids are accepted only as 24 lowercase hex digits. Any other form is 404 in a path, 400 in a body or a query filter.
- Public GET endpoints also accept HEAD.
- Entities are never used as request or response bodies; separate DTOs (records) are. Password hashes never appear in a response.
- Search text is never interpreted as a regex (it is escaped), ignores case, and matches partially.

## Session and CSRF

- Server session with an HttpOnly, SameSite=Lax cookie. `rememberMe: true` adds a 7-day remember-me cookie.
- CSRF: `XSRF-TOKEN` cookie (readable by JS), sent back as the `X-XSRF-TOKEN` header on every state-changing request, including login and registration.
- `GET /api/v1/auth/csrf` → 204, sets the cookie.
- Password attempt limit: after 10 failures in 15 minutes for the same user name and client IP, 429 with `Retry-After`. Unknown user names count the same way; a successful login resets the counter. Password checks under `/me` have the same limit (per user). A user name alone is never locked. IPv6 addresses count by their first 64 bits. Registration is limited to 20 successful accounts per IP per 15 minutes (429).
- Changing the password keeps the session that made the change and invalidates all other sessions and remember-me cookies of that user.
- The client IP comes from the `X-Forwarded-For` header written by the frontend proxy.
- The session id is renewed at login. A user who is banned, deactivated or given another role sees the new state on the next request of an open session (banned or deactivated: the session ends, 401).

| Endpoint | Access | Description |
|---|---|---|
| `POST /auth/register` | everyone | `{firstName, lastName, username, email, password}` → 201 `UserMe`. Does not log in. Taken user name or email: 409 with `errors` |
| `POST /auth/login` | everyone | `{username, password, rememberMe}` → 200 `UserMe`. Failure: 401 with one uniform message (never reveals whether the account exists or is banned) |
| `POST /auth/logout` | everyone | 204 |
| `GET /auth/me` | everyone | 200 `{ "user": UserMe \| null }` |

Rules: first and last name 1-75, user name 2-75 (`[A-Za-z0-9._-]`), valid email up to 75, password 8-72 bytes (bcrypt limit). User name and email are unique regardless of case, enforced by a unique index.

`UserMe`: `{id, firstName, lastName, username, email, role: "USER"|"ADMIN", avatarUrl|null, createdAt}`

## My account (session required)

| Endpoint | Description |
|---|---|
| `PUT /me` | `{firstName, lastName, email, password}` → 200 `UserMe`. Wrong password: 400, `errors.password` |
| `PUT /me/password` | `{currentPassword, newPassword}` → 204. Wrong: 400, `errors.currentPassword` |
| `PUT /me/avatar` | multipart `image` → 200 `UserMe` |
| `POST /me/deactivate` | `{password}` → 204, the session ends. The last active administrator cannot deactivate themselves (409) |

## Catalogue (readable by everyone)

| Endpoint | Description |
|---|---|
| `GET /movies?q=&genreId=&actorId=&page=&size=&sort=` | Paged `MovieCard`. `q` searches movie titles, actor names and genre names. Filters combine with AND. `sort`: `newest` (added, newest first, default), `release` (newest first), `rating` (highest first), `title` (Turkish alphabet, a superset of the English order) |
| `GET /movies/random?exclude=` | `MovieCard`; 404 when there are no movies. If the excluded movie is the only one, it is returned |
| `GET /movies/{id}` | `MovieDetail` |
| `GET /movies/{id}/similar` | Up to 4 `MovieCard` sharing a genre |
| `GET /movies/{id}/comments?page=&size=` | Paged `Comment`, newest first |
| `POST /movies/{id}/comments` | Session required. `{text}` 1-1200, trimmed → 201 `Comment` |
| `DELETE /comments/{id}` | Author or ADMIN → 204, others 403 |
| `GET /actors?q=&page=&size=` | Paged `Actor`, by name |
| `GET /actors/{id}` | `Actor` |
| `GET /genres`, `GET /languages` | `[{id, name}]`, by name |

- `Palette`: `{bg, ink, accent, accentInk}`, each `#rrggbb`.
- `Theme`: `{light: Palette, dark: Palette}`, extracted from the poster on upload. Both palettes keep the poster's own hue.
  - `light.bg` is a light to mid tone, relative luminance at least 0.25; `dark.bg` is a deep tone, relative luminance at most 0.06.
  - Contrast `ink`/`bg` and `accentInk`/`accent` is at least 4.5:1 in both. `accent`/`bg` is at least 3:1 in both.
- `MovieCard`: `{id, title, description, releaseDate: "yyyy-MM-dd", rating: number, posterUrl, posterThumbUrl, theme, genres: [{id,name}], languages: [{id,name}]}`
- `MovieDetail`: `MovieCard` + `{trailerUrl|null, actors: [Actor]}`
- `Actor`: `{id, name, gender: "FEMALE"|"MALE"|"OTHER", photoUrl|null, photoThumbUrl|null}`
- `Comment`: `{id, text, createdAt, author: {id, username, avatarUrl|null}}`. Author data is not copied into the comment; it is linked by id. The author stays visible after the account is closed.

## Administration (`/api/v1/admin/**`, ADMIN only)

| Endpoint | Description |
|---|---|
| `POST /admin/movies`, `PUT /admin/movies/{id}` | multipart: `data` (JSON) + `image` (required on create, optional on update) → 201/200 `MovieDetail` |
| `DELETE /admin/movies/{id}` | 204. Also deletes its comments and poster files |
| `POST /admin/actors`, `PUT /admin/actors/{id}` | multipart `data` `{name, gender}` + optional `image`. An update without an image KEEPS the old one |
| `DELETE /admin/actors/{id}` | 409 when used by a movie |
| `POST/PUT/DELETE /admin/genres[/{id}]`, `/admin/languages[/{id}]` | `{name}` 1-75. 201/200/204. Deleting one in use: 409 |
| `GET /admin/users?q=&role=&status=&page=&size=` | Paged `AdminUser` = `UserMe` + `{status: "ACTIVE"\|"BANNED"\|"DEACTIVATED"}` |
| `PUT /admin/users/{id}/role` | `{role}` → 200 `AdminUser` |
| `PUT /admin/users/{id}/status` | `{status: "ACTIVE"\|"BANNED"}` → 200 `AdminUser` |

- Movie `data`: `{title 1-200, description 1-5000, releaseDate, rating 0-10, trailerUrl|null (http/https only), genreIds 1+, languageIds 1+, actorIds}`. Unknown id: 400. Saving while something is being deleted can never leave a deleted actor, genre or language on a movie.
- Duplicate name (movie, actor, genre, language; ignoring case, with I/ı/İ/i treated as equal): 409.
- Administrators cannot change their own role or status: 409.

## Images

- JPEG and PNG, up to 15 MB and 40 megapixels. A JPEG with more than 20 scans (SOS) is 415. At most 2 images are processed at a time, 1 per user; a full queue is 503.
- Avatars are scaled to at most 512 px and re-encoded on the server. EXIF/GPS, comments and similar metadata, and anything appended after the image, are removed from posters and actor photos. The EXIF orientation is always honoured.
- Posters and actor photos also get a small version at most 480 px wide (`posterThumbUrl`, `photoThumbUrl`), deleted together with the original. Lists and rails use the small version.
- The type is detected from the content, never from the client's header; an undecodable file is 415.
- The server generates the file name (UUID); the client's name is never used. Files are written to a temporary file and moved atomically.
- `GET /media/images/{file}` → the image, `Cache-Control: public, max-age=31536000, immutable`, `X-Content-Type-Options: nosniff`. Nothing outside the root folder is reachable.
- URLs in responses are relative: `/media/images/....jpg`.
- When an image is replaced or its record deleted, the old file is removed after the database write succeeds. If the database write fails, the new file is removed.

## Health

`GET /actuator/health` → 200. All other actuator endpoints are off. The frontend does not proxy this one.

## Frontend

### Routes

`/`, `/movies`, `/movies/{id}`, `/actors`, `/actors/{id}`, `/login`, `/register`, `/account`, `/admin/movies`, `/admin/actors`, `/admin/genres`, `/admin/languages`, `/admin/members`. Query parameters: `genre`, `sort`, `page` (starts at 1), `next` (return path after login).

### Language

- Turkish and English. URLs are the same in both languages.
- Chosen in this order: the `cineverse_locale` cookie (`tr` or `en`), the browser's `Accept-Language`, English.
- The switch is available on every page, including on phones, and applies without losing typed text or the current page. `<html lang>`, page titles, Open Graph tags, dates and numbers follow it. SSR already renders the right language.
- Every user-visible string, `aria-label` and error message is translated. Both locale files have exactly the same keys.
- Content entered by administrators and members (titles, descriptions, genres, comments) is shown as entered.

### Appearance

- Three choices: system (default), light, dark. Stored in the `cineverse_appearance` cookie (`light` or `dark`; absent means system).
- SSR renders the right appearance with no flash, and system mode follows changes of the device setting live, without JavaScript.
- Movie pages use `theme.light` or `theme.dark`; all other pages, dialogs and the admin panel have a light and a dark neutral palette. `color-scheme` is set so native controls match.
- Text contrast is at least 4.5:1 in both.
