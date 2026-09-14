#!/usr/bin/env bash
set -euo pipefail

readonly app_root=/opt/palgam
readonly compose_file="$app_root/compose/compose.yaml"
readonly env_file="$app_root/env/be.env"

readonly target_image_tag="${BE_IMAGE_TAG:-}"
[[ "$target_image_tag" =~ ^sha-[0-9a-f]{40}$ ]] || {
  echo "BE_IMAGE_TAG must be an immutable sha-<40 lowercase hexadecimal characters> tag." >&2
  exit 1
}
test -f "$compose_file" && test -f "$env_file" || {
  echo "Missing deployment compose file or server environment file." >&2
  exit 1
}

set -a
. "$env_file"
set +a
export BE_IMAGE_TAG="$target_image_tag"

printf '%s' "$GHCR_TOKEN" | docker login ghcr.io --username "$GHCR_USERNAME" --password-stdin

export BE_IMAGE_TAG
docker compose --env-file "$env_file" -f "$compose_file" up -d --wait postgres
docker compose --env-file "$env_file" -f "$compose_file" pull be
docker compose --env-file "$env_file" -f "$compose_file" up -d --no-deps --wait be

curl --fail --silent --show-error --connect-timeout 5 --max-time 10 \
  http://127.0.0.1:8080/actuator/health >/dev/null
echo "BE deployment completed: $BE_IMAGE:$BE_IMAGE_TAG"
