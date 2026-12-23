#!/usr/bin/env bash
# Compact production snapshot for agents. Counts only; no secrets, OTPs, or raw env.
set -euo pipefail

APP_DIR="${APP_DIR:-/opt/catalog-studio}"
cd "$APP_DIR"
COMPOSE=(sudo docker compose --env-file .env.gcp -f docker-compose.yml -f docker-compose.gcp.yml)

redact() {
  sed -E 's/[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/[email]/g; s/\b[6-9][0-9]{9}\b/[mobile]/g; s/(Bearer |token=|password=)[^[:space:]]+/\1[redacted]/Ig'
}

count_log() {
  local container="$1"
  local since="$2"
  local pattern="$3"
  sudo docker logs --since "$since" "$container" 2>&1 | grep -cE "$pattern" || true
}

echo "vm_time=$(date -Is)"
echo "compose_ps_begin"
"${COMPOSE[@]}" ps --format 'table {{.Name}}\t{{.Status}}' || sudo docker ps --format 'table {{.Names}}\t{{.Status}}'
echo "compose_ps_end"

for pair in \
  "platform-api:catalog-studio-platform-api-1" \
  "supplier-service:catalog-studio-supplier-service-1" \
  "support-service:catalog-studio-support-service-1" \
  "api-gateway:catalog-studio-api-gateway-1"
do
  name="${pair%%:*}"
  container="${pair##*:}"
  if sudo docker inspect "$container" >/dev/null 2>&1; then
    echo "${name}_status=$(sudo docker inspect -f '{{.State.Status}} {{.State.Health.Status}}' "$container" 2>/dev/null || sudo docker inspect -f '{{.State.Status}}' "$container")"
  else
    echo "${name}_status=missing"
  fi
done

API="catalog-studio-platform-api-1"
echo "unhandled_1h=$(count_log "$API" 1h 'Unhandled error')"
echo "missing_header_1h=$(count_log "$API" 1h 'MissingRequestHeaderException')"
echo "otp_email_queued_24h=$(count_log "$API" 24h 'OTP email queued')"
echo "otp_email_fail_24h=$(count_log "$API" 24h 'OTP email was not delivered|Failed to send SMTP')"
echo "otp_sms_queued_24h=$(count_log "$API" 24h 'OTP SMS queued')"
echo "otp_sms_fail_24h=$(count_log "$API" 24h 'OTP SMS failed')"
echo "otp_whatsapp_queued_24h=$(count_log "$API" 24h 'OTP WhatsApp queued')"
echo "otp_whatsapp_fail_24h=$(count_log "$API" 24h 'OTP WhatsApp failed|Meta WhatsApp OTP HTTP')"

echo "recent_errors_begin"
sudo docker logs --since 6h "$API" 2>&1 | grep -E ' ERROR |Unhandled error' | tail -n 20 | redact
echo "recent_errors_end"

echo "disk=$(df -h / | awk 'NR==2 {print $5 " used of " $2}')"
echo "analyze_done=1"
