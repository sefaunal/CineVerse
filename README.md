# CineVerse

A movie catalogue with actors and member comments. Every movie brings its own colours: when a poster is uploaded, the server extracts its dominant colours and the whole interface takes them on, in a light and a dark version.

- Movie stage, genre filter, "Pick a movie for me" and full-screen search (`/` or `Ctrl+K`)
- Movie and actor pages with trailers and comments
- Membership: sign up, log in, profile, photo, password, closing the account
- Admin panel for movies, actors, genres, languages and members
- English and Turkish, light and dark

## Layout

```
backend/    REST API: Java 25, Spring Boot 4.2, MongoDB
frontend/   Interface: Nuxt 4, Vue 3, TypeScript, Tailwind CSS 4
deploy/     docker-compose.yaml and .env.example
docs/       api.md, the contract between backend and frontend
data/       Images and database (created during setup, never committed)
```

Only the port of the frontend is published; it passes `/api` and `/media` on to the backend.

## Setup with Docker

All you need is Docker with the Compose plugin. In this example the application lives in `/cineverse`.

```bash
# Creating a folder in the root directory takes administrator rights; afterwards it is yours.
sudo mkdir -p /cineverse
sudo chown "$(id -u):$(id -g)" /cineverse
git clone https://github.com/sefaunal/CineVerse.git /cineverse
cd /cineverse

# Folders for everything persistent. The images are written by user 1000:1000.
mkdir -p data/images data/mongo
sudo chown 1000:1000 data/images

cp deploy/.env.example deploy/.env
```

Open `deploy/.env` and fill in:

| Variable | Value |
|---|---|
| `MONGO_PASSWORD` | Output of `openssl rand -hex 24` |
| `CINEVERSE_REMEMBER_ME_KEY` | Output of `openssl rand -hex 32` |
| `CINEVERSE_ADMIN_USERNAME`, `_EMAIL`, `_PASSWORD` | Details of the first administrator |

The file explains the other settings. Then start it:

```bash
docker compose -f deploy/docker-compose.yaml up -d --build
```

The site opens at `http://localhost:3000`. `CINEVERSE_PORT` changes the port.

If it does not start, `docker compose -f deploy/docker-compose.yaml logs backend` tells you why. The usual reasons: the folders were not created, `data/images` does not belong to `CINEVERSE_UID:CINEVERSE_GID`, or a required value in `.env` is empty.

### First administrator

When all three `CINEVERSE_ADMIN_*` values are set and the database has no administrator, the account is created at startup. You can then remove the password from `.env`. After logging in, add genres and languages first, then your first movie.

### HTTPS

To put the site on the internet, place a reverse proxy such as nginx or Caddy in front of it and set this in `deploy/.env`:

```
CINEVERSE_COOKIE_SECURE=true
CINEVERSE_TRUST_PROXY=true
CINEVERSE_PUBLIC_URL=https://movies.example.com
```

The application serves its own scripts and styles compressed, but not HTML and API responses. Turn that on in the reverse proxy (Caddy: `encode zstd gzip`, nginx: `gzip on` and `gzip_types application/json application/problem+json`).

With two proxies in a row (Cloudflare and nginx, for example) the application only sees the address written by the last one and takes every visitor for the same IP, so they all share the limits on attempts and registrations. In such a setup, make the inner proxy write the real visitor address it received from the outer one as the only value (nginx: `real_ip_header` and `set_real_ip_from`, then `proxy_set_header X-Forwarded-For $remote_addr`).

The reverse proxy has to write the `X-Forwarded-For` header and accept bodies of at least 16 MB (nginx: `client_max_body_size 16m`). The port should be reachable by the proxy only: with `CINEVERSE_TRUST_PROXY=true`, anyone who reaches the site directly can forge their IP address.

### Backup

Everything lives in `data/`. The simplest way is to stop the services and copy the folder:

```bash
docker compose -f deploy/docker-compose.yaml stop
sudo tar czf cineverse-backup.tar.gz data
docker compose -f deploy/docker-compose.yaml start
```

Do not copy `data/mongo` while MongoDB is running; the backup may be broken. For a backup without downtime, use `mongodump` for the database and a plain copy for the images:

```bash
docker compose -f deploy/docker-compose.yaml exec -T mongo sh -c \
  'mongodump --quiet --archive --gzip -u "$MONGO_INITDB_ROOT_USERNAME" -p "$MONGO_INITDB_ROOT_PASSWORD" --authenticationDatabase admin --db CineVerse' \
  > cineverse-db.gz
tar czf cineverse-images.tar.gz data/images
```

Keep `deploy/.env` as well.

To restore a folder backup, unpack it while the services are down:

```bash
docker compose -f deploy/docker-compose.yaml down
sudo tar xzf cineverse-backup.tar.gz
docker compose -f deploy/docker-compose.yaml up -d
```

A `mongodump` backup is restored while the services are running. `--drop` deletes the current content of the collections in the backup:

```bash
docker compose -f deploy/docker-compose.yaml exec -T mongo sh -c \
  'mongorestore --archive --gzip --drop -u "$MONGO_INITDB_ROOT_USERNAME" -p "$MONGO_INITDB_ROOT_PASSWORD" --authenticationDatabase admin' \
  < cineverse-db.gz
sudo tar xzf cineverse-images.tar.gz
```

## Development

You need Java 25, Node.js 24 and Docker.

```bash
# 1. MongoDB
docker run -d --name cineverse-mongo -p 127.0.0.1:27017:27017 mongo:8.0

# 2. Backend, http://localhost:8080 (writes images to data/images in the root of the repository)
cd backend
export CINEVERSE_REMEMBER_ME_KEY=a-long-key-that-is-only-used-for-development
export CINEVERSE_ADMIN_USERNAME=admin CINEVERSE_ADMIN_EMAIL=admin@example.com CINEVERSE_ADMIN_PASSWORD=admin-password
./mvnw spring-boot:run

# 3. Frontend, http://localhost:3000 (in another terminal)
cd frontend
npm install
npm run dev
```

The frontend takes the address of the backend from `NUXT_BACKEND_URL`; the default is `http://localhost:8080`.

### Translations

Everything in the repository is in English except the translations: `frontend/i18n/locales/` for the interface and `backend/src/main/resources/messages*.properties` for the messages of the API. Both languages have to have the same keys; keys used in the frontend are type-checked.

## Tests

```bash
cd backend && ./mvnw test              # needs Docker, starts MongoDB itself
cd frontend && npm run typecheck
cd frontend && npm test                # unit tests
cd frontend && npm run test:e2e        # Playwright, against a running site
cd frontend && npm run test:e2e:stack  # Playwright, on a clean installation it starts and removes
```

## License

[GPL-3.0](LICENSE)
