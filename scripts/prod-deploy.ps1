# Fast production deploy from this laptop. Do not use Cloud Shell in the browser.
#
#   powershell -File scripts\prod-login.ps1          # once
#   powershell -File scripts\prod-deploy.ps1 -Service platform-api
#   powershell -File scripts\prod-deploy.ps1 -Service dashboard
#   powershell -File scripts\prod-deploy.ps1 -All
#   powershell -File scripts\prod-deploy.ps1 -Service platform-api -FromWorktree
#
# Default source is git HEAD, not a dirty Windows tree.

param(
  [string[]]$Service = @("platform-api"),
  [switch]$All,
  [switch]$FromWorktree,
  [switch]$SkipSmoke
)

$ErrorActionPreference = "Stop"
. (Join-Path $PSScriptRoot "prod\common.ps1")

$allowed = @(
  "platform-api",
  "supplier-service",
  "support-service",
  "billing-ledger-service",
  "catalog-search-service",
  "api-gateway",
  "labels-pdf-service",
  "dashboard",
  "meesho-browser-worker"
)

if ($All) {
  $Service = $allowed
} else {
  $Service = @($Service | ForEach-Object { $_ -split "," } | ForEach-Object { $_.Trim() } | Where-Object { $_ })
}

foreach ($name in $Service) {
  if ($allowed -notcontains $name) {
    throw "Unknown service '$name'. Allowed: $($allowed -join ', ')"
  }
}

Assert-CsGcloudAuth

$repo = Get-CsRepoRoot
$git = "C:\Program Files\Git\bin\git.exe"
if (-not (Test-Path $git)) { $git = "git" }

$lock = $null
$stage = Join-Path $env:TEMP ("cs-prod-deploy-" + [guid]::NewGuid().ToString("n"))
New-Item -ItemType Directory -Path $stage | Out-Null

try {
  $lock = Enter-CsFileLock -Name "prod-deploy.lock" -WaitSeconds 0

  $dirty = & $git -C $repo status --porcelain --untracked-files=no
  if ($dirty -and -not $FromWorktree) {
    Write-Host "Working tree has uncommitted tracked changes. Deploying git HEAD only."
    Write-Host "Pass -FromWorktree to include those local edits."
  }

  $tarPath = Join-Path $stage "cs-prod.tar"
  if ($FromWorktree) {
    Write-Host "==> Packing working tree tracked files"
    $listFile = Join-Path $stage "files.txt"
    & $git -C $repo ls-files | Set-Content -Path $listFile -Encoding ascii
    if ($LASTEXITCODE -ne 0) { throw "git ls-files failed" }
    Push-Location $repo
    try {
      & tar.exe -cf $tarPath -T $listFile
      if ($LASTEXITCODE -ne 0) { throw "tar failed" }
    } finally {
      Pop-Location
    }
  } else {
    Write-Host "==> Packing git HEAD"
    & $git -C $repo archive --format=tar -o $tarPath HEAD
    if ($LASTEXITCODE -ne 0) { throw "git archive failed" }
  }

  $vmScript = Join-Path $stage "vm-deploy.sh"
  $scriptText = [System.IO.File]::ReadAllText((Join-Path $PSScriptRoot "prod\vm-deploy.sh"))
  $scriptText = $scriptText -replace "`r`n", "`n"
  [System.IO.File]::WriteAllText($vmScript, $scriptText)

  Write-Host "==> Uploading source to $($script:CsProdVm)"
  Invoke-CsScp -Source $tarPath -Destination "$($script:CsProdVm):/tmp/cs-prod.tar"
  Invoke-CsScp -Source $vmScript -Destination "$($script:CsProdVm):/tmp/cs-vm-deploy.sh"

  $serviceArgs = ($Service -join " ")
  Write-Host "==> Rebuilding on VM: $serviceArgs"
  Invoke-CsSsh -Command "chmod +x /tmp/cs-vm-deploy.sh && bash /tmp/cs-vm-deploy.sh /tmp/cs-prod.tar $serviceArgs"

  if (-not $SkipSmoke) {
    Write-Host "==> Public smoke"
    $failed = @()
    foreach ($probe in (Get-CsPublicProbes)) {
      $mark = if ($probe.ok) { "OK" } else { "FAIL" }
      Write-Host ("{0} {1} {2}" -f $mark, $probe.status, $probe.name)
      if (-not $probe.ok) { $failed += $probe.name }
    }
    if ($failed.Count -gt 0) {
      throw "Deploy finished but smoke failed: $($failed -join ', ')"
    }
  }

  Write-Host "Deploy complete."
} finally {
  Exit-CsFileLock -Stream $lock
  if (Test-Path $stage) { Remove-Item -Recurse -Force $stage }
}
