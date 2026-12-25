# Copy live credential values from the VM .env.gcp into GCP Secret Manager.
# Prints secret names and byte lengths only. Never prints secret values.
$ErrorActionPreference = "Stop"
. (Join-Path $PSScriptRoot "common.ps1")

$gcloud = Get-CsGcloud
$project = $script:CsProdProject
$vm = $script:CsProdVm
$keys = @(
  "JWT_SECRET",
  "DATABASE_PASSWORD",
  "INTERNAL_API_KEY",
  "AI_API_KEY",
  "ZEPTOMAIL_SEND_TOKEN",
  "ZOHO_MAIL_PASSWORD",
  "ZOHO_CAMPAIGNS_CLIENT_SECRET",
  "ZOHO_CAMPAIGNS_REFRESH_TOKEN",
  "GSTINAPI_API_KEY",
  "GOOGLE_MAPS_API_KEY",
  "TINGILY_PASSWORD",
  "TINGILY_TOKEN",
  "CASHFREE_SECRET_KEY",
  "AMAZON_LWA_CLIENT_SECRET",
  "CATALOGSTUDIO_SMS_API_TOKEN",
  "CATALOGSTUDIO_WHATSAPP_API_TOKEN",
  "DATA_ENCRYPTION_KEY"
)

function Secret-Id([string]$Key) {
  return "catalog-studio-" + ($Key.ToLowerInvariant() -replace "_", "-")
}

$remotePy = @'
import os
from pathlib import Path
src = Path("/opt/catalog-studio/.env.gcp")
out = Path("/tmp/cs-sm-upload")
if out.exists():
    for child in out.iterdir():
        child.unlink()
else:
    out.mkdir(mode=0o700)
wanted = {
  "JWT_SECRET","DATABASE_PASSWORD","INTERNAL_API_KEY","AI_API_KEY",
  "ZEPTOMAIL_SEND_TOKEN","ZOHO_MAIL_PASSWORD",
  "ZOHO_CAMPAIGNS_CLIENT_SECRET","ZOHO_CAMPAIGNS_REFRESH_TOKEN","GSTINAPI_API_KEY",
  "GOOGLE_MAPS_API_KEY","TINGILY_PASSWORD","TINGILY_TOKEN",
  "CASHFREE_SECRET_KEY","AMAZON_LWA_CLIENT_SECRET",
  "CATALOGSTUDIO_SMS_API_TOKEN","CATALOGSTUDIO_WHATSAPP_API_TOKEN"
}
found = []
for raw in src.read_text().splitlines():
    line = raw.strip()
    if not line or line.startswith("#") or "=" not in line:
        continue
    key, value = line.split("=", 1)
    key = key.strip()
    value = value.strip()
    if len(value) >= 2 and value[0] == value[-1] and value[0] in ("'", '"'):
        value = value[1:-1]
    if key in wanted and value:
        path = out / key
        path.write_text(value)
        os.chmod(path, 0o600)
        found.append(key)
dek = out / "DATA_ENCRYPTION_KEY"
if not dek.exists():
    import subprocess
    raw = subprocess.check_output(["openssl", "rand", "-base64", "48"], text=True).strip()
    dek.write_text(raw)
    os.chmod(dek, 0o600)
    found.append("DATA_ENCRYPTION_KEY")
print("extracted_count=" + str(len(found)))
for key in found:
    print("extracted_key=" + key)
'@

$stagePy = Join-Path $env:TEMP "cs-sm-extract.py"
[System.IO.File]::WriteAllText($stagePy, ($remotePy -replace "`r`n", "`n"))
Invoke-CsScp -Source $stagePy -Destination "${vm}:/tmp/cs-sm-extract.py"
Invoke-CsSsh -Command "sudo python3 /tmp/cs-sm-extract.py && sudo chmod 700 /tmp/cs-sm-upload && sudo chown -R `$(whoami) /tmp/cs-sm-upload /tmp/cs-sm-extract.py"

$localDir = Join-Path $env:TEMP ("cs-sm-local-" + [guid]::NewGuid().ToString("n"))
New-Item -ItemType Directory -Path $localDir | Out-Null
try {
  foreach ($key in $keys) {
    $secretId = Secret-Id $key
    $localFile = Join-Path $localDir $key
    try {
      Invoke-CsScp -Source "${vm}:/tmp/cs-sm-upload/$key" -Destination $localFile
    } catch {
      Write-Host "skip_missing=$secretId"
      continue
    }
    if (-not (Test-Path $localFile) -or ((Get-Item $localFile).Length -lt 1)) {
      Write-Host "skip_empty=$secretId"
      continue
    }
    Write-Host ("ready=" + $secretId + " bytes=" + (Get-Item $localFile).Length)
    $prev = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    & $gcloud secrets describe $secretId --project=$project 1>$null 2>$null
    $exists = ($LASTEXITCODE -eq 0)
    $ErrorActionPreference = $prev
    if ($exists) {
      & $gcloud secrets versions add $secretId --project=$project --data-file=$localFile | Out-Null
      if ($LASTEXITCODE -ne 0) { throw "Failed to add version for $secretId" }
      Write-Host "updated=$secretId"
    } else {
      & $gcloud secrets create $secretId --project=$project --replication-policy=automatic --data-file=$localFile | Out-Null
      if ($LASTEXITCODE -ne 0) { throw "Failed to create $secretId" }
      Write-Host "created=$secretId"
    }
    Remove-Item -Force $localFile
  }
} finally {
  if (Test-Path $localDir) { Remove-Item -Recurse -Force $localDir }
  Invoke-CsSsh -Command "rm -rf /tmp/cs-sm-upload /tmp/cs-sm-extract.py" | Out-Null
  if (Test-Path $stagePy) { Remove-Item -Force $stagePy }
}
