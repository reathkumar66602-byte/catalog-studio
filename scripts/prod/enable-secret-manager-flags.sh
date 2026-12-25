#!/usr/bin/env bash
# Turn on Secret Manager flags and keep DATA_ENCRYPTION_KEY in .env.gcp as fallback.
# Prints only status lines. Never prints secret values.
set -euo pipefail

ENV_FILE="/opt/catalog-studio/.env.gcp"
if [[ ! -f "$ENV_FILE" ]]; then
  echo "missing_env=1"
  exit 1
fi

TOKEN="$(curl -fsS -H "Metadata-Flavor: Google" \
  "http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/token" \
  | python3 -c 'import json,sys; print(json.load(sys.stdin)["access_token"])')"

BODY="$(mktemp)"
code="$(curl -sS -o "$BODY" -w "%{http_code}" \
  -H "Authorization: Bearer ${TOKEN}" \
  "https://secretmanager.googleapis.com/v1/projects/catalog-studio-prod/secrets/catalog-studio-data-encryption-key/versions/latest:access")"
if [[ "$code" != "200" ]]; then
  echo "data_key_access_status=${code}"
  rm -f "$BODY"
  exit 1
fi

python3 - "$ENV_FILE" "$BODY" <<'PY'
import base64, json, sys
from pathlib import Path

env_path = Path(sys.argv[1])
payload = json.loads(Path(sys.argv[2]).read_text())
dek = base64.b64decode(payload["payload"]["data"]).decode("utf-8").strip()
if len(dek) < 16:
    raise SystemExit("data_key_too_short")

lines = env_path.read_text().splitlines()
wanted = {
    "GCP_SECRET_MANAGER_ENABLED": "true",
    "GCP_PROJECT_ID": "catalog-studio-prod",
    "GCP_SECRET_PREFIX": "catalog-studio-",
    "DATA_ENCRYPTION_KEY": dek,
}
seen = set()
out = []
for line in lines:
    stripped = line.strip()
    if not stripped or stripped.startswith("#") or "=" not in line:
        out.append(line)
        continue
    key = line.split("=", 1)[0].strip()
    if key in wanted:
        out.append(f"{key}={wanted[key]}")
        seen.add(key)
    else:
        out.append(line)
for key, value in wanted.items():
    if key not in seen:
        out.append(f"{key}={value}")
env_path.write_text("\n".join(out) + "\n")
print("flags_updated=1")
print("data_key_fallback=written")
print("data_key_bytes=" + str(len(dek)))
PY

rm -f "$BODY"
chmod 600 "$ENV_FILE"
