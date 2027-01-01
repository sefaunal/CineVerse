#!/usr/bin/env bash
# Starts a clean installation, runs the browser tests, then removes the installation with its data.
#   npm run test:e2e:stack                        all tests, with the existing images
#   E2E_BUILD=1 npm run test:e2e:stack            builds the images first
#   npm run test:e2e:stack -- search.spec.ts      selected tests
set -euo pipefail

frontend="$(cd "$(dirname "$0")/../.." && pwd)"
port="${E2E_PORT:-3100}"
project="cineverse-e2e-$port"
work="$(mktemp -d)"
random() { od -An -tx1 -N"$1" /dev/urandom | tr -d ' \n'; }

mkdir -p "$work/data/images" "$work/data/mongo"
export E2E_BASE_URL="http://localhost:$port" E2E_ADMIN_USERNAME=e2eadmin E2E_FRESH=1
E2E_ADMIN_PASSWORD="$(random 12)"
export E2E_ADMIN_PASSWORD
cat > "$work/env" <<EOF
CINEVERSE_PORT=$port
CINEVERSE_HOST_DATA_DIR=$work/data
CINEVERSE_UID=$(id -u)
CINEVERSE_GID=$(id -g)
# The tests register members from separate addresses, because registrations are limited per address.
CINEVERSE_TRUST_PROXY=true
MONGO_USERNAME=cineverse
MONGO_PASSWORD=$(random 24)
CINEVERSE_REMEMBER_ME_KEY=$(random 32)
CINEVERSE_ADMIN_USERNAME=$E2E_ADMIN_USERNAME
CINEVERSE_ADMIN_EMAIL=e2eadmin@example.com
CINEVERSE_ADMIN_PASSWORD=$E2E_ADMIN_PASSWORD
EOF
compose() { docker compose -p "$project" -f "$frontend/../deploy/docker-compose.yaml" --env-file "$work/env" "$@"; }

finish() {
  status=$?
  if [ "$status" -ne 0 ]; then
    compose logs --no-color --tail 80 backend frontend || true
  fi
  compose down --volumes --timeout 5 || true
  # The MongoDB files belong to another user, so they are deleted from inside a container.
  docker run --rm -v "$work/data:/data" --entrypoint sh mongo:8.0 -c 'rm -rf /data/mongo /data/images' || true
  rm -rf "$work"
  exit "$status"
}
trap finish EXIT

compose up -d --wait --wait-timeout 180 ${E2E_BUILD:+--build}
cd "$frontend"
npx playwright test "$@"
