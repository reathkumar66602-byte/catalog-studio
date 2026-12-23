# Fast production analysis. HTTP probes run locally in seconds.
# SSH log summary runs only when gcloud is logged in, and is cached so parallel agents share one result.
#
#   powershell -File scripts\prod-analyze.ps1
#   powershell -File scripts\prod-analyze.ps1 -Quick
#   powershell -File scripts\prod-analyze.ps1 -Fresh

param(
  [switch]$Quick,
  [switch]$Fresh,
  [int]$CacheSeconds = 45
)

$ErrorActionPreference = "Stop"
. (Join-Path $PSScriptRoot "prod\common.ps1")

Ensure-CsOpsDir
$cachePath = Join-Path $script:CsOpsDir "prod-analyze-cache.json"

function Read-AnalyzeCache {
  if ($Fresh -or -not (Test-Path $cachePath)) { return $null }
  $age = ((Get-Date) - (Get-Item $cachePath).LastWriteTime).TotalSeconds
  if ($age -gt $CacheSeconds) { return $null }
  try {
    return Get-Content -Raw -Path $cachePath | ConvertFrom-Json
  } catch {
    return $null
  }
}

function Write-AnalyzeCache {
  param($Report)
  ($Report | ConvertTo-Json -Depth 6) | Set-Content -Path $cachePath -Encoding UTF8
}

$cached = Read-AnalyzeCache
if ($cached -and -not $Quick) {
  Write-Host "Using shared analysis cache ($CacheSeconds s). Pass -Fresh to bypass."
  $cached | ConvertTo-Json -Depth 6
  if (-not $cached.ok) { exit 1 }
  exit 0
}

Write-Host "==> Public probes"
$probes = @(Get-CsPublicProbes)
$probeFailed = @($probes | Where-Object { -not $_.ok })
foreach ($probe in $probes) {
  $mark = if ($probe.ok) { "OK" } else { "FAIL" }
  Write-Host ("{0} {1} {2}" -f $mark, $probe.status, $probe.name)
}

$remote = $null
$auth = $false
try { $auth = Test-CsGcloudAuth } catch { $auth = $false }

if (-not $Quick -and $auth) {
  $analyzeLock = $null
  try {
    $analyzeLock = Enter-CsFileLock -Name "prod-analyze.lock" -WaitSeconds 40
    $cached = Read-AnalyzeCache
    if ($cached -and -not $Fresh) {
      Write-Host "Another agent finished analysis; using shared cache."
      $cached | ConvertTo-Json -Depth 6
      if (-not $cached.ok) { exit 1 }
      exit 0
    }

    Write-Host "==> VM log summary"
    $stage = Join-Path $env:TEMP ("cs-prod-analyze-" + [guid]::NewGuid().ToString("n"))
    New-Item -ItemType Directory -Path $stage | Out-Null
    try {
      $vmScript = Join-Path $stage "vm-analyze.sh"
      $scriptText = [System.IO.File]::ReadAllText((Join-Path $PSScriptRoot "prod\vm-analyze.sh"))
      $scriptText = $scriptText -replace "`r`n", "`n"
      [System.IO.File]::WriteAllText($vmScript, $scriptText)
      Invoke-CsScp -Source $vmScript -Destination "$($script:CsProdVm):/tmp/cs-vm-analyze.sh"
      $remote = Invoke-CsSsh -Command "chmod +x /tmp/cs-vm-analyze.sh && bash /tmp/cs-vm-analyze.sh" | Out-String
      Write-Host $remote
    } finally {
      if (Test-Path $stage) { Remove-Item -Recurse -Force $stage }
    }
  } finally {
    Exit-CsFileLock -Stream $analyzeLock
  }
} elseif (-not $Quick -and -not $auth) {
  Write-Host "gcloud is not logged in. HTTP analysis only. For VM logs run: powershell -File scripts\prod-login.ps1"
}

$report = [pscustomobject]@{
  ok = ($probeFailed.Count -eq 0)
  checkedAt = (Get-Date).ToString("o")
  origin = $script:CsProdOrigin
  probes = $probes
  gcloudAuth = $auth
  remote = $remote
}

if (-not $Quick) {
  Write-AnalyzeCache -Report $report
}

Write-Host ""
Write-Host ($(if ($report.ok) { "PROD_OK" } else { "PROD_FAIL" }))
$report | ConvertTo-Json -Depth 6
if (-not $report.ok) { exit 1 }
