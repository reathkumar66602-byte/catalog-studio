# Shared helpers for Catalog Studio production deploy and analysis.
# Dot-source from scripts/prod-deploy.ps1 and scripts/prod-analyze.ps1.

$script:CsProdProject = "catalog-studio-prod"
$script:CsProdZone = "asia-south1-a"
$script:CsProdVm = "catalog-studio-vm"
$script:CsProdOrigin = "https://www.catalogstudio.in"
$script:CsProdAppDir = "/opt/catalog-studio"
$script:CsOpsDir = Join-Path $env:LOCALAPPDATA "catalog-studio"

function Get-CsRepoRoot {
  return (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
}

function Get-CsGcloud {
  $candidates = @(
    (Join-Path $env:LOCALAPPDATA "Google\Cloud SDK\google-cloud-sdk\bin\gcloud.cmd"),
    "C:\Program Files (x86)\Google\Cloud SDK\google-cloud-sdk\bin\gcloud.cmd",
    "C:\Program Files\Google\Cloud SDK\google-cloud-sdk\bin\gcloud.cmd"
  )
  foreach ($path in $candidates) {
    if ($path -and (Test-Path $path)) { return $path }
  }
  $cmd = Get-Command gcloud.cmd, gcloud -ErrorAction SilentlyContinue | Select-Object -First 1
  if ($cmd) { return $cmd.Source }
  throw "Google Cloud SDK is not installed. Install it, then run scripts\prod-login.ps1 once."
}

function Test-CsGcloudAuth {
  $gcloud = Get-CsGcloud
  $prev = $ErrorActionPreference
  $ErrorActionPreference = "Continue"
  try {
    $account = & $gcloud auth list --filter="status:ACTIVE" --format="value(account)" 2>$null
    return -not [string]::IsNullOrWhiteSpace(($account | Out-String).Trim())
  } finally {
    $ErrorActionPreference = $prev
  }
}

function Assert-CsGcloudAuth {
  if (Test-CsGcloudAuth) { return }
  $gcloud = Get-CsGcloud
  throw @"
Local gcloud is not logged in. Browser Cloud Shell is too slow for agents.
Run this once on this laptop, then retry:

  powershell -File scripts\prod-login.ps1

Or:
  & '$gcloud' auth login
  & '$gcloud' config set project $($script:CsProdProject)
"@
}

function Invoke-CsGcloud {
  param([Parameter(ValueFromRemainingArguments = $true)][string[]]$GcloudArgs)
  $gcloud = Get-CsGcloud
  & $gcloud @GcloudArgs
  if ($LASTEXITCODE -ne 0) {
    throw "gcloud failed ($LASTEXITCODE): $($GcloudArgs -join ' ')"
  }
}

function Invoke-CsSsh {
  param(
    [Parameter(Mandatory = $true)][string]$Command,
    [int]$TimeoutSec = 0
  )
  Assert-CsGcloudAuth
  $sshArgs = @(
    "compute", "ssh", $script:CsProdVm,
    "--project=$($script:CsProdProject)",
    "--zone=$($script:CsProdZone)",
    "--quiet",
    "--command=$Command"
  )
  if ($TimeoutSec -gt 0) {
    $sshArgs += "--ssh-flag=-oConnectTimeout=$TimeoutSec"
  }
  Invoke-CsGcloud @sshArgs
}

function Invoke-CsScp {
  param(
    [Parameter(Mandatory = $true)][string]$Source,
    [Parameter(Mandatory = $true)][string]$Destination
  )
  Assert-CsGcloudAuth
  Invoke-CsGcloud compute scp $Source $Destination `
    --project=$($script:CsProdProject) `
    --zone=$($script:CsProdZone) `
    --quiet
}

function Ensure-CsOpsDir {
  if (-not (Test-Path $script:CsOpsDir)) {
    New-Item -ItemType Directory -Path $script:CsOpsDir | Out-Null
  }
}

function Enter-CsFileLock {
  param(
    [Parameter(Mandatory = $true)][string]$Name,
    [int]$WaitSeconds = 0
  )
  Ensure-CsOpsDir
  $path = Join-Path $script:CsOpsDir $Name
  $deadline = (Get-Date).AddSeconds($WaitSeconds)
  while ($true) {
    try {
      $stream = [System.IO.File]::Open($path, "OpenOrCreate", "ReadWrite", "None")
      $stream.SetLength(0)
      $bytes = [System.Text.Encoding]::UTF8.GetBytes("pid=$PID started=$((Get-Date).ToString('o'))")
      $stream.Write($bytes, 0, $bytes.Length)
      $stream.Flush()
      return $stream
    } catch [System.IO.IOException] {
      if ((Get-Date) -ge $deadline) {
        throw "Another Catalog Studio prod job holds $Name. Wait for it to finish instead of starting a second deploy."
      }
      Start-Sleep -Seconds 2
    }
  }
}

function Exit-CsFileLock {
  param($Stream)
  if ($null -ne $Stream) {
    $Stream.Close()
    $Stream.Dispose()
  }
}

function Invoke-CsHttpProbe {
  param(
    [Parameter(Mandatory = $true)][string]$Name,
    [Parameter(Mandatory = $true)][string]$Url,
    [string]$Method = "GET",
    [int[]]$AllowedStatus = @(200),
    [int]$TimeoutSec = 12
  )
  $bodyFile = Join-Path $env:TEMP ("cs-probe-" + $Name + ".txt")
  $codeText = & curl.exe -sS -o $bodyFile -w "%{http_code}" -X $Method --max-time $TimeoutSec $Url
  $code = 0
  [void][int]::TryParse(($codeText | Out-String).Trim(), [ref]$code)
  $body = ""
  if (Test-Path $bodyFile) {
    $body = (Get-Content -Raw -Path $bodyFile -ErrorAction SilentlyContinue)
    if ($null -eq $body) { $body = "" }
    $body = $body.Trim()
    if ($body.Length -gt 240) { $body = $body.Substring(0, 240) }
  }
  $ok = $AllowedStatus -contains $code
  [pscustomobject]@{
    name = $Name
    url = $Url
    status = $code
    ok = $ok
    body = $body
  }
}

function Get-CsPublicProbes {
  $origin = $script:CsProdOrigin
  return @(
    (Invoke-CsHttpProbe -Name "home" -Url "$origin/" -AllowedStatus @(200)),
    (Invoke-CsHttpProbe -Name "site" -Url "$origin/api/v1/site" -AllowedStatus @(200)),
    (Invoke-CsHttpProbe -Name "ping-missing-key" -Url "$origin/api/v1/extension/ping" -AllowedStatus @(200, 400, 401, 403)),
    (Invoke-CsHttpProbe -Name "otp-capabilities" -Url "$origin/api/v1/auth/mobile-otp/capabilities" -AllowedStatus @(200)),
    (Invoke-CsHttpProbe -Name "me-unauth" -Url "$origin/api/v1/me" -AllowedStatus @(401, 403)),
    (Invoke-CsHttpProbe -Name "wholesale-categories" -Url "$origin/api/v1/wholesale/categories" -AllowedStatus @(200, 401, 403)),
    (Invoke-CsHttpProbe -Name "support-categories" -Url "$origin/api/v1/support/categories" -AllowedStatus @(200, 401, 403))
  )
}
