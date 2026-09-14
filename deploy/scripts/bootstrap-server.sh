#!/usr/bin/env bash
set -euo pipefail

# Run manually on the server once, after copying deploy/ there. This script never creates
# secrets; create /opt/palgam/env/be.env from deploy/env/be.env.example first.
readonly app_root=/opt/palgam
readonly data_root=/srv/palgam-data
readonly compose_root="$app_root/compose"
readonly env_file="$app_root/env/be.env"

test -f "$env_file" || {
  echo "Missing $env_file. Copy deploy/env/be.env.example and set real secret values first." >&2
  exit 1
}

sudo install -d -o ubuntu -g ubuntu -m 0755 "$compose_root" "$app_root/logs"
sudo install -d -o 999 -g 999 -m 0700 "$data_root/postgres"
sudo install -o ubuntu -g ubuntu -m 0750 deploy/compose.yaml "$compose_root/compose.yaml"
sudo install -o ubuntu -g ubuntu -m 0750 deploy/scripts/deploy-be.sh "$compose_root/deploy-be.sh"
sudo chmod 0750 "$compose_root/deploy-be.sh"
sudo chmod 0600 "$env_file"

echo "Server deployment files are ready. Run $compose_root/deploy-be.sh only after GHCR credentials are configured."
