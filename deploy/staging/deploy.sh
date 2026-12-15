#!/usr/bin/env bash
set -euo pipefail

# Invoked over SSH with a GitHub commit and owner/repository; never source .env.
sha="${1:?commit SHA required}"
repository="${2:?repository required}"
[[ "$sha" =~ ^[0-9a-f]{40}$ ]] || { echo 'Invalid commit SHA' >&2; exit 1; }
[[ "$repository" =~ ^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$ ]] || { echo 'Invalid repository' >&2; exit 1; }
repository="${repository,,}"
stage_dir=/opt/coparking/vehicle-management-project/deploy/staging
cd "$stage_dir"
test -f .env || { echo 'Missing staging .env' >&2; exit 1; }

# A second lock also prevents overlapping deployments outside GitHub Actions.
exec 9>/tmp/coparking-staging-deploy.lock
flock -n 9 || { echo 'Another staging deployment is running' >&2; exit 1; }
override="$(mktemp)"
trap 'rm -f "$override"' EXIT
cat > "$override" <<'YAML'
services:
  backend:
    ports: !reset []
    networks:
      - coparking
      - staging-db
      - staging-services
networks:
  staging-db:
    external: true
    name: coparking-staging-db-network
  staging-services:
    external: true
    name: coparking-staging-services-network
YAML

export BACKEND_IMAGE="ghcr.io/${repository}/coparking-backend:${sha}"
# The shared Compose file still validates this variable. Frontend runs on
# Vercel; this script neither pulls nor starts the frontend service.
export FRONTEND_IMAGE="ghcr.io/${repository}/coparking-frontend:${sha}"
compose=(docker compose --env-file "$stage_dir/.env" -f "$stage_dir/docker-compose.yml" -f "$override")
"${compose[@]}" config -q
"${compose[@]}" pull backend
"${compose[@]}" up -d --no-deps --pull never backend

wait_for_health() {
  local service="$1" id health
  id="$("${compose[@]}" ps -q "$service")"
  [[ -n "$id" ]] || { echo "$service container not found" >&2; return 1; }
  for ((attempt=0; attempt<60; attempt++)); do
    health="$(docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' "$id")"
    case "$health" in
      healthy) echo "$service is healthy"; return 0 ;;
      unhealthy|exited|dead) echo "$service is $health; inspect its logs on the server" >&2; return 1 ;;
    esac
    sleep 5
  done
  echo "$service did not become healthy within 5 minutes" >&2
  return 1
}

wait_for_health backend
echo "Backend staging deployment completed for $sha; frontend is managed by Vercel"
