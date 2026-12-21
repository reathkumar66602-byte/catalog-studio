#!/usr/bin/env bash
# Host-level microservice health watchdog for GCP VM.
# Runs independently of platform-api so you still get alerted if platform-api itself crashes.
#
# Install on GCP VM (runs every 2 minutes):
#   chmod +x /opt/catalog-studio/scripts/gcp-health-watchdog.sh
#   (crontab -l 2>/dev/null; echo "*/2 * * * * /opt/catalog-studio/scripts/gcp-health-watchdog.sh >> /var/log/catalog-studio-watchdog.log 2>&1") | crontab -
#
# Required env vars in /opt/catalog-studio/.env.gcp:
#   ALERT_EMAILS=admin@catalogstudio.in
#   ZEPTOMAIL_SEND_TOKEN=... (or uses ZOHO_MAIL_FROM)
# Optional:
#   ALERT_WHATSAPP_NUMBERS=9198XXXXXXXX
#   CATALOGSTUDIO_WHATSAPP_SEND_ENABLED=true
#   CATALOGSTUDIO_WHATSAPP_API_TOKEN=...
#   CATALOGSTUDIO_WHATSAPP_FROM_NUMBER=...
#   CATALOGSTUDIO_WHATSAPP_TEMPLATE_ALIAS=...

set -euo pipefail

APP_DIR="${APP_DIR:-/opt/catalog-studio}"
ENV_FILE="${APP_DIR}/.env.gcp"
STATE_DIR="/tmp/catalog-studio-watchdog"
mkdir -p "$STATE_DIR"

env_get() {
  local key="$1"
  local default="${2:-}"
  if [[ ! -f "$ENV_FILE" ]]; then
    echo "$default"
    return
  fi
  local value
  value="$(grep -E "^${key}=" "$ENV_FILE" | tail -n1 | cut -d= -f2- | tr -d '\r' || true)"
  if [[ -z "$value" ]]; then
    echo "$default"
  else
    echo "$value"
  fi
}

ALERT_EMAILS="$(env_get ALERT_EMAILS support@catalogstudio.in)"
ZEPTO_URL="$(env_get ZEPTOMAIL_API_URL https://api.zeptomail.in/v1.1/email)"
ZEPTO_TOKEN="$(env_get ZEPTOMAIL_SEND_TOKEN "")"
FROM_EMAIL="$(env_get ZOHO_MAIL_FROM support@catalogstudio.in)"
FROM_NAME="$(env_get ZOHO_MAIL_FROM_NAME "Catalog Studio Monitor")"

WA_ENABLED="$(env_get CATALOGSTUDIO_WHATSAPP_SEND_ENABLED false)"
WA_NUMBERS="$(env_get ALERT_WHATSAPP_NUMBERS "")"
WA_API_URL="$(env_get CATALOGSTUDIO_WHATSAPP_API_URL https://graph.facebook.com/v21.0)"
WA_TOKEN="$(env_get CATALOGSTUDIO_WHATSAPP_API_TOKEN "")"
WA_PHONE_ID="$(env_get CATALOGSTUDIO_WHATSAPP_FROM_NUMBER "")"
WA_TEMPLATE="$(env_get CATALOGSTUDIO_WHATSAPP_TEMPLATE_ALIAS "")"
WA_LANG="$(env_get CATALOGSTUDIO_WHATSAPP_TEMPLATE_LANGUAGE en)"
MUTED_SERVICES="$(env_get WATCHDOG_MUTED_SERVICES meesho-browser-worker)"

alerts_muted() {
  local name="$1"
  local item
  IFS=',' read -ra ITEMS <<< "$MUTED_SERVICES"
  for item in "${ITEMS[@]}"; do
    item="$(echo "$item" | xargs | tr '[:upper:]' '[:lower:]')"
    [[ -z "$item" ]] && continue
    if [[ "$item" == "$(echo "$name" | tr '[:upper:]' '[:lower:]')" ]]; then
      return 0
    fi
  done
  return 1
}

send_email_alert() {
  local subject="$1"
  local body="$2"
  if [[ -z "$ZEPTO_TOKEN" || -z "$ALERT_EMAILS" ]]; then
    echo "[$(date -Is)] Skip email alert (ZEPTOMAIL_SEND_TOKEN or ALERT_EMAILS missing): $subject"
    return
  fi
  IFS=',' read -ra EMAILS <<< "$ALERT_EMAILS"
  for email in "${EMAILS[@]}"; do
    email="$(echo "$email" | xargs)"
    [[ -z "$email" ]] && continue
    local payload
    payload=$(cat <<EOF
{
  "from": {"address": "${FROM_EMAIL}", "name": "${FROM_NAME}"},
  "to": [{"email_address": {"address": "${email}"}}],
  "subject": "${subject}",
  "htmlbody": "<pre style='font-family:monospace;font-size:13px'>${body}</pre>"
}
EOF
)
    curl -fsS -X POST "$ZEPTO_URL" \
      -H "Accept: application/json" \
      -H "Content-Type: application/json" \
      -H "Authorization: Zoho-enczapikey ${ZEPTO_TOKEN}" \
      -d "$payload" >/dev/null || echo "[$(date -Is)] Failed to send ZeptoMail to $email"
  done
}

send_whatsapp_alert() {
  local text="$1"
  if [[ "$WA_ENABLED" != "true" || -z "$WA_TOKEN" || -z "$WA_PHONE_ID" || -z "$WA_TEMPLATE" || -z "$WA_NUMBERS" ]]; then
    return
  fi
  IFS=',' read -ra NUMS <<< "$WA_NUMBERS"
  for num in "${NUMS[@]}"; do
    num="$(echo "$num" | tr -cd '0-9')"
    [[ -z "$num" ]] && continue
    local payload
    payload=$(cat <<EOF
{
  "messaging_product": "whatsapp",
  "to": "${num}",
  "type": "template",
  "template": {
    "name": "${WA_TEMPLATE}",
    "language": {"code": "${WA_LANG}"},
    "components": [{"type": "body", "parameters": [{"type": "text", "text": "${text}"}]}]
  }
}
EOF
)
    curl -fsS -X POST "${WA_API_URL}/${WA_PHONE_ID}/messages" \
      -H "Authorization: Bearer ${WA_TOKEN}" \
      -H "Content-Type: application/json" \
      -d "$payload" >/dev/null || echo "[$(date -Is)] Failed to send WhatsApp to $num"
  done
}

check_target() {
  local name="$1"
  local url="$2"
  local state_file="${STATE_DIR}/${name}.state"
  local fail_file="${STATE_DIR}/${name}.fails"

  local prev_state="UP"
  [[ -f "$state_file" ]] && prev_state="$(cat "$state_file")"
  local fails=0
  [[ -f "$fail_file" ]] && fails="$(cat "$fail_file")"

  if curl -fsS --max-time 6 "$url" >/dev/null 2>&1; then
    echo "0" > "$fail_file"
    if [[ "$prev_state" == "DOWN" ]]; then
      echo "UP" > "$state_file"
      local msg="Service ${name} is BACK UP (${url}) at $(date -Is)"
      echo "[$(date -Is)] RECOVERED: $msg"
      if alerts_muted "$name"; then
        echo "[$(date -Is)] MUTED: skipped recovery alert for ${name}"
      else
        send_email_alert "[Catalog Studio RECOVERED] ${name} is BACK UP" "$msg"
        send_whatsapp_alert "$msg"
      fi
    fi
  else
    fails=$((fails + 1))
    echo "$fails" > "$fail_file"
    if [[ "$fails" -ge 2 && "$prev_state" != "DOWN" ]]; then
      echo "DOWN" > "$state_file"
      local msg="Service ${name} is DOWN! Failed ${fails} consecutive checks on ${url} at $(date -Is)"
      echo "[$(date -Is)] CRITICAL: $msg"
      if alerts_muted "$name"; then
        echo "[$(date -Is)] MUTED: skipped DOWN alert for ${name}"
      else
        send_email_alert "[Catalog Studio CRITICAL] ${name} is DOWN" "$msg"
        send_whatsapp_alert "$msg"
      fi
    fi
  fi
}

meesho_health_url() {
  local raw
  raw="$(env_get MEESHO_BROWSER_WORKER_URL http://127.0.0.1:8091)"
  raw="${raw%/}"
  # Host cron cannot resolve Docker DNS names; home-exit tunnel is published on the VM loopback.
  raw="${raw/http:\/\/meesho-browser-worker:/http:\/\/127.0.0.1:}"
  raw="${raw/http:\/\/host.docker.internal:/http:\/\/127.0.0.1:}"
  if [[ "$raw" == */actuator/health || "$raw" == */health ]]; then
    echo "$raw"
  else
    echo "${raw}/actuator/health"
  fi
}

check_target "platform-api" "http://127.0.0.1:8082/actuator/health"
check_target "supplier-service" "http://127.0.0.1:8081/actuator/health"
check_target "support-service" "http://127.0.0.1:8083/actuator/health"
check_target "api-gateway" "http://127.0.0.1:8080/actuator/health"
check_target "labels-pdf-service" "http://127.0.0.1:8092/health"
check_target "meesho-browser-worker" "$(meesho_health_url)"
check_target "dashboard-https" "https://www.catalogstudio.in"
