#!/usr/bin/env bash
# Verify the VM can read Secret Manager values. Prints status and byte length only.
set -euo pipefail

TOKEN="$(curl -fsS -H "Metadata-Flavor: Google" \
  "http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/token" \
  | python3 -c 'import json,sys; print(json.load(sys.stdin)["access_token"])')"

if [[ -z "$TOKEN" ]]; then
  echo "token=missing"
  exit 1
fi
echo "token=present"

for secret in \
  catalog-studio-jwt-secret \
  catalog-studio-data-encryption-key \
  catalog-studio-database-password \
  catalog-studio-internal-api-key \
  catalog-studio-ai-api-key \
  catalog-studio-zoho-mail-password \
  catalog-studio-gstinapi-api-key \
  catalog-studio-tingily-password \
  catalog-studio-cashfree-secret-key \
  catalog-studio-amazon-lwa-client-secret \
  catalog-studio-catalogstudio-sms-api-token \
  catalog-studio-catalogstudio-whatsapp-api-token
do
  body="$(mktemp)"
  code="$(curl -sS -o "$body" -w "%{http_code}" \
    -H "Authorization: Bearer ${TOKEN}" \
    "https://secretmanager.googleapis.com/v1/projects/catalog-studio-prod/secrets/${secret}/versions/latest:access")"
  length="$(python3 -c 'import json,base64,sys; raw=open(sys.argv[1]).read();
data=json.loads(raw).get("payload",{}).get("data","");
print(len(base64.b64decode(data)) if data else 0)' "$body")"
  rm -f "$body"
  echo "secret=${secret} status=${code} bytes=${length}"
  if [[ "$code" != "200" || "$length" -lt 1 ]]; then
    exit 1
  fi
done
echo "verify_done=1"
