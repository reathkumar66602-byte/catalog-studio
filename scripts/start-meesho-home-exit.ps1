# Run Meesho browser worker on this Tata Fiber laptop and reverse-tunnel it to GCP.
# Keep this window open. Laptop must stay awake on Tata Fiber.
#
#   powershell -ExecutionPolicy Bypass -File .\scripts\start-meesho-home-exit.ps1

$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
$WorkerDir = Join-Path $Root "services\meesho-browser-worker"
$gcloud = "C:\Users\HP\AppData\Local\Google\Cloud SDK\google-cloud-sdk\bin\gcloud.cmd"
if (-not (Test-Path $gcloud)) { $gcloud = "gcloud" }

$env:PORT = "8091"
$env:MEESHO_WORKER_BIND = "127.0.0.1"
$env:MEESHO_BROWSER_ALLOW_DIRECT = "true"
$env:MEESHO_PLAYWRIGHT_CHANNEL = "chrome"
if (-not $env:INTERNAL_API_KEY) { $env:INTERNAL_API_KEY = "catalog-studio-internal" }

Set-Location $WorkerDir
if (-not (Test-Path "node_modules\playwright")) {
  Write-Host "Installing worker npm packages..."
  npm install --omit=dev
}

Write-Host "Starting meesho-browser-worker on 127.0.0.1:8091 (Chrome, Tata Fiber direct)..."
$worker = Start-Process -FilePath "node" -ArgumentList "src\server.js" -WorkingDirectory $WorkerDir -PassThru -WindowStyle Hidden -RedirectStandardOutput (Join-Path $Root "logs\meesho-home-worker.out.log") -RedirectStandardError (Join-Path $Root "logs\meesho-home-worker.err.log")
Start-Sleep -Seconds 2

Write-Host "Opening reverse tunnel VM:18091 -> this laptop:8091 (keep this process running)..."
Write-Host "Do not close this window. Do not sleep the laptop."
& $gcloud compute ssh catalog-studio-vm `
  --project=catalog-studio-prod `
  --zone=asia-south1-a `
  --ssh-flag="-N" `
  --ssh-flag="-o ServerAliveInterval=30" `
  --ssh-flag="-o ExitOnForwardFailure=yes" `
  --ssh-flag="-R 0.0.0.0:18091:127.0.0.1:8091"
