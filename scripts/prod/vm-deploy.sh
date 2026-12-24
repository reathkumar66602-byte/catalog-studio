#!/usr/bin/env bash
# Runs on the GCP VM. Extracts a source tarball and rebuilds only the requested services.
set -euo pipefail

APP_DIR="${APP_DIR:-/opt/catalog-studio}"
TAR_PATH="${1:-}"
shift || true
SERVICES=("$@")

if [[ -z "$TAR_PATH" || ! -f "$TAR_PATH" ]]; then
  echo "Usage: vm-deploy.sh /tmp/cs-prod.tgz [service ...]"
  exit 1
fi
if [[ ${#SERVICES[@]} -eq 0 ]]; then
  SERVICES=(platform-api)
fi
if [[ ! -f "$APP_DIR/.env.gcp" ]]; then
  echo "Missing $APP_DIR/.env.gcp"
  exit 1
fi

LOCK_FILE="/var/lock/catalog-studio-deploy.lock"
exec 9>"$LOCK_FILE"
if ! flock -n 9; then
  echo "Another production deploy is already running on the VM."
  exit 2
fi

STAGE="$(mktemp -d /tmp/cs-prod-extract.XXXXXX)"
cleanup() {
  rm -rf "$STAGE"
}
trap cleanup EXIT

echo "==> Extracting $TAR_PATH"
tar -xf "$TAR_PATH" -C "$STAGE"

echo "==> Syncing source into $APP_DIR (keeping .env.gcp)"
if command -v rsync >/dev/null 2>&1; then
  sudo rsync -a --delete \
    --exclude '.env' \
    --exclude '.env.gcp' \
    --exclude '.env.local' \
    --exclude 'uploads/' \
    --exclude 'logs/' \
    --exclude 'certs/' \
    "$STAGE"/ "$APP_DIR"/
else
  sudo tar -xf "$TAR_PATH" -C "$APP_DIR" --exclude '.env.gcp' --exclude '.env'
fi

sudo rm -rf \
  "$APP_DIR/catalog-studio-backend/src/main/java/com/catalogstudio/wholesale" \
  "$APP_DIR/catalog-studio-backend/src/test/java/com/catalogstudio/wholesale" \
  "$APP_DIR/services/identity-service" \
  "$APP_DIR/services/product-service" \
  "$APP_DIR/services/marketplace-service" \
  "$APP_DIR/services/billing-service" \
  "$APP_DIR/services/notification-service" \
  "$APP_DIR/services/media-service"

cd "$APP_DIR"
COMPOSE=(sudo docker compose --env-file .env.gcp -f docker-compose.yml -f docker-compose.gcp.yml)

echo "==> Rebuilding: ${SERVICES[*]}"
"${COMPOSE[@]}" up -d --build --no-deps "${SERVICES[@]}"

health_url() {
  case "$1" in
    platform-api) echo "http://127.0.0.1:8082/actuator/health" ;;
    supplier-service) echo "http://127.0.0.1:8081/actuator/health" ;;
    support-service) echo "http://127.0.0.1:8083/actuator/health" ;;
    api-gateway) echo "http://127.0.0.1:8080/actuator/health" ;;
    billing-ledger-service) echo "http://127.0.0.1:8084/actuator/health" ;;
    catalog-search-service) echo "http://127.0.0.1:8085/actuator/health" ;;
    labels-pdf-service) echo "http://127.0.0.1:8092/health" ;;
    dashboard) echo "http://127.0.0.1/" ;;
    meesho-browser-worker) echo "http://127.0.0.1:8091/actuator/health" ;;
    *) echo "" ;;
  esac
}

for service in "${SERVICES[@]}"; do
  url="$(health_url "$service")"
  if [[ -z "$url" ]]; then
    echo "No health URL for $service; waiting 8s"
    sleep 8
    continue
  fi
  echo "==> Waiting for $service"
  ok=0
  for i in $(seq 1 60); do
    if curl -fsS --max-time 5 "$url" >/dev/null 2>&1; then
      echo "$service is up"
      ok=1
      break
    fi
    sleep 5
  done
  if [[ "$ok" -ne 1 ]]; then
    echo "$service failed to become healthy"
    "${COMPOSE[@]}" logs --tail=80 "$service" || true
    exit 1
  fi
done

echo "==> Public smoke"
curl -fsS -o /dev/null -w "public_site=%{http_code}\n" https://www.catalogstudio.in/api/v1/site
"${COMPOSE[@]}" ps
echo "Deploy finished."
