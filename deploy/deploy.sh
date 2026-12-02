#!/usr/bin/env bash
# Run on the server inside the checkout holding docker-compose.yml and .env.
# Env in: IMAGE_PREFIX, TAG (new version); optional GHCR_USER/GHCR_TOKEN to log in to GHCR.
set -euo pipefail
cd "$(dirname "$0")/.."

: "${IMAGE_PREFIX:?}" "${TAG:?}"
[ -f .env ] || { echo ".env missing" >&2; exit 1; }

if [ -n "${GHCR_TOKEN:-}" ]; then
  echo "$GHCR_TOKEN" | docker login ghcr.io -u "${GHCR_USER:?}" --password-stdin
fi

setvar() { # setvar KEY VALUE: replace or append in .env
  if grep -q "^$1=" .env; then sed -i.bak "s|^$1=.*|$1=$2|" .env && rm -f .env.bak; else echo "$1=$2" >> .env; fi
}
getvar() { grep "^$1=" .env | tail -1 | cut -d= -f2-; }

OLD_TAG="$(getvar TAG || true)"
OLD_PREFIX="$(getvar IMAGE_PREFIX || true)"
setvar IMAGE_PREFIX "$IMAGE_PREFIX"
setvar TAG "$TAG"

healthy() { # backend healthy implies db healthy; frontend only starts after backend
  for _ in $(seq 1 30); do
    docker compose ps backend --format '{{.Health}}' | grep -qx healthy && return 0
    sleep 5
  done
  return 1
}

docker compose pull backend frontend
docker compose up -d
if healthy; then
  docker image prune -f >/dev/null
  echo "Deployed $TAG"
  exit 0
fi

echo "Health check failed for $TAG" >&2
if [ -n "$OLD_TAG" ] && [ "$OLD_TAG" != "$TAG" ]; then
  echo "Rolling back to $OLD_TAG" >&2
  setvar IMAGE_PREFIX "${OLD_PREFIX:-$IMAGE_PREFIX}"
  setvar TAG "$OLD_TAG"
  docker compose up -d
fi
exit 1
