# Copy production Postgres schema + data into local PostgreSQL.
# Does not print secrets, dumps, or row contents.
#
#   powershell -File scripts/prod-login.ps1
#   powershell -File scripts/copy-prod-db-to-local.ps1
#
# Defaults match this laptop: localhost, user root, password root.
# If root cannot log in, the script bootstraps that role with postgres/root.

param(
  [string]$HostName = "localhost",
  [string]$Port = "5432",
  [string]$User = "root",
  [string]$Password = "root",
  [string]$BootstrapUser = "postgres",
  [string]$BootstrapPassword = "root"
)

$ErrorActionPreference = "Stop"
. (Join-Path $PSScriptRoot "prod\common.ps1")

function Get-PgTool([string]$Name) {
  $candidates = @(
    "C:\Program Files\PostgreSQL\19\bin\$Name.exe",
    "C:\Program Files\PostgreSQL\18\bin\$Name.exe",
    "C:\Program Files\PostgreSQL\17\bin\$Name.exe",
    "C:\Program Files\PostgreSQL\16\bin\$Name.exe"
  )
  foreach ($path in $candidates) {
    if (Test-Path $path) { return $path }
  }
  $cmd = Get-Command $Name -ErrorAction SilentlyContinue
  if ($cmd) { return $cmd.Source }
  throw "$Name not found. Install PostgreSQL client tools."
}

function Invoke-Psql {
  param(
    [string]$DbUser,
    [string]$DbPassword,
    [string]$Database,
    [string]$Sql
  )
  $env:PGPASSWORD = $DbPassword
  $psql = Get-PgTool "psql"
  $out = & $psql -h $HostName -p $Port -U $DbUser -d $Database -v ON_ERROR_STOP=1 -tAc $Sql
  if ($LASTEXITCODE -ne 0) { throw "psql failed for user $DbUser db $Database" }
  return ($out | Out-String).Trim()
}

function Test-LocalLogin([string]$DbUser, [string]$DbPassword) {
  $env:PGPASSWORD = $DbPassword
  $psql = Get-PgTool "psql"
  & $psql -h $HostName -p $Port -U $DbUser -d postgres -tAc "SELECT 1" 1>$null 2>$null
  return ($LASTEXITCODE -eq 0)
}

Assert-CsGcloudAuth

$psql = Get-PgTool "psql"
$pgRestore = Get-PgTool "pg_restore"
$databases = @("catalog_studio", "catalog_studio_supplier", "catalog_studio_support")

if (-not (Test-LocalLogin $User $Password)) {
  Write-Host "Local login $User failed. Bootstrapping role with $BootstrapUser."
  if (-not (Test-LocalLogin $BootstrapUser $BootstrapPassword)) {
    throw "Cannot log in to local Postgres as $User or $BootstrapUser."
  }
  $roleExists = Invoke-Psql -DbUser $BootstrapUser -DbPassword $BootstrapPassword -Database postgres -Sql "SELECT 1 FROM pg_roles WHERE rolname = '$User'"
  if ($roleExists -ne "1") {
    Invoke-Psql -DbUser $BootstrapUser -DbPassword $BootstrapPassword -Database postgres -Sql "CREATE ROLE $User LOGIN SUPERUSER PASSWORD '$Password';" | Out-Null
  } else {
    Invoke-Psql -DbUser $BootstrapUser -DbPassword $BootstrapPassword -Database postgres -Sql "ALTER ROLE $User WITH LOGIN SUPERUSER PASSWORD '$Password';" | Out-Null
  }
  if (-not (Test-LocalLogin $User $Password)) {
    throw "Local role $User still cannot log in."
  }
}

$stage = Join-Path $env:TEMP ("cs-prod-db-" + [guid]::NewGuid().ToString("n"))
New-Item -ItemType Directory -Path $stage | Out-Null
$lock = $null

try {
  $lock = Enter-CsFileLock -Name "prod-db-copy.lock" -WaitSeconds 0

  $vmScript = Join-Path $stage "vm-dump-db.sh"
  $scriptText = [System.IO.File]::ReadAllText((Join-Path $PSScriptRoot "prod\vm-dump-db.sh"))
  $scriptText = $scriptText -replace "`r`n", "`n"
  [System.IO.File]::WriteAllText($vmScript, $scriptText)

  Write-Host "==> Dumping production databases on the VM"
  Invoke-CsScp -Source $vmScript -Destination "$($script:CsProdVm):/tmp/cs-vm-dump-db.sh"
  Invoke-CsSsh -Command "chmod +x /tmp/cs-vm-dump-db.sh && bash /tmp/cs-vm-dump-db.sh /tmp/cs-prod-dumps"

  foreach ($db in $databases) {
    $localDump = Join-Path $stage "$db.dump"
    Write-Host "==> Downloading $db.dump"
    Invoke-CsScp -Source "$($script:CsProdVm):/tmp/cs-prod-dumps/$db.dump" -Destination $localDump
    if (-not (Test-Path $localDump) -or ((Get-Item $localDump).Length -lt 100)) {
      throw "Dump for $db is missing or too small."
    }
  }

  $vectorAvailable = Invoke-Psql -DbUser $User -DbPassword $Password -Database postgres -Sql "SELECT 1 FROM pg_available_extensions WHERE name = 'vector'"
  if ($vectorAvailable -ne "1") {
    throw "Local PostgreSQL is missing the pgvector extension required by catalog_studio_support. Install pgvector for this Postgres version, then retry."
  }

  foreach ($db in $databases) {
    Write-Host "==> Recreating local database $db"
    Invoke-Psql -DbUser $User -DbPassword $Password -Database postgres -Sql "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = '$db' AND pid <> pg_backend_pid();" | Out-Null
    Invoke-Psql -DbUser $User -DbPassword $Password -Database postgres -Sql "DROP DATABASE IF EXISTS $db;" | Out-Null
    Invoke-Psql -DbUser $User -DbPassword $Password -Database postgres -Sql "CREATE DATABASE $db OWNER $User;" | Out-Null

    Write-Host "==> Restoring $db"
    $env:PGPASSWORD = $Password
    & $pgRestore -h $HostName -p $Port -U $User -d $db --no-owner --no-acl --exit-on-error (Join-Path $stage "$db.dump")
    if ($LASTEXITCODE -ne 0) { throw "pg_restore failed for $db" }

    $tables = Invoke-Psql -DbUser $User -DbPassword $Password -Database $db -Sql "SELECT count(*) FROM information_schema.tables WHERE table_schema='public' AND table_type='BASE TABLE';"
    Write-Host "$db tables=$tables"
  }

  Invoke-CsSsh -Command "rm -rf /tmp/cs-prod-dumps /tmp/cs-vm-dump-db.sh" | Out-Null
  Write-Host "Local copy complete. Connect with user $User on ${HostName}:${Port}."
} finally {
  Exit-CsFileLock -Stream $lock
  Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
  if (Test-Path $stage) { Remove-Item -Recurse -Force $stage }
}
