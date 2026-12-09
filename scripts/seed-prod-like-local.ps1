# Apply prod-like demo inventory + sales orders to local catalog_studio DB.
# Requires PostgreSQL client and demo seller from DevDataSeeder.

param(
  [string]$HostName = "localhost",
  [string]$Port = "5432",
  [string]$Database = "catalog_studio",
  [string]$User = "postgres",
  [string]$Password = "root"
)

$ErrorActionPreference = "Stop"
$psql = @(
  "C:\Program Files\PostgreSQL\17\bin\psql.exe",
  "C:\Program Files\PostgreSQL\16\bin\psql.exe",
  "psql"
) | Where-Object { $_ -eq "psql" -or (Test-Path $_) } | Select-Object -First 1

if (-not $psql) { throw "psql not found. Install PostgreSQL client tools." }

$sql = Join-Path $PSScriptRoot "seed-prod-like-local.sql"
$env:PGPASSWORD = $Password
& $psql -h $HostName -p $Port -U $User -d $Database -f $sql
if ($LASTEXITCODE -ne 0) { throw "Seed failed with exit $LASTEXITCODE" }
Write-Host "Local DB updated with prod-like inventory + analytics orders."
