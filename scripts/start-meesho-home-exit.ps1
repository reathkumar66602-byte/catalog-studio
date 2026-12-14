# Run Meesho browser worker on this Tata Fiber laptop and reverse-tunnel it to GCP.
# Keep this window open. Laptop must stay awake on Tata Fiber.
#
#   powershell -ExecutionPolicy Bypass -File .\scripts\start-meesho-home-exit.ps1

$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
$WorkerDir = Join-Path $Root "services\meesho-browser-worker"
$LogDir = Join-Path $Root "logs"
New-Item -ItemType Directory -Force -Path $LogDir | Out-Null
$keyFile = Join-Path $LogDir "meesho-internal.env"
if ((-not $env:INTERNAL_API_KEY) -and (Test-Path $keyFile)) {
  Get-Content $keyFile | ForEach-Object {
    if ($_ -match '^INTERNAL_API_KEY=(.+)$') { $env:INTERNAL_API_KEY = $Matches[1].Trim() }
  }
}
if (-not $env:INTERNAL_API_KEY) {
  throw "Set INTERNAL_API_KEY or put INTERNAL_API_KEY=... in logs\meesho-internal.env (must match the VM)."
}

$env:PORT = "8091"
$env:MEESHO_WORKER_BIND = "127.0.0.1"
$env:MEESHO_BROWSER_ALLOW_DIRECT = "true"
$env:MEESHO_PLAYWRIGHT_CHANNEL = "chrome"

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
# gcloud on Windows uses PuTTY, which ignores OpenSSH -R/-o flags. Use ssh.exe.
ssh -i "$env:USERPROFILE\.ssh\google_compute_engine" `
  -o IdentitiesOnly=yes `
  -o StrictHostKeyChecking=accept-new `
  -o ServerAliveInterval=30 `
  -o ExitOnForwardFailure=yes `
  -N `
  -R 0.0.0.0:18091:127.0.0.1:8091 `
  HP@8.231.124.207
