# One-time local login so deploy/analyze can SSH without Cloud Shell in the browser.
$ErrorActionPreference = "Stop"
. (Join-Path $PSScriptRoot "prod\common.ps1")

$gcloud = Get-CsGcloud
Write-Host "Opening Google login for Catalog Studio production..."
& $gcloud auth login
if ($LASTEXITCODE -ne 0) { throw "gcloud auth login failed" }
& $gcloud config set project $script:CsProdProject
if ($LASTEXITCODE -ne 0) { throw "gcloud config set project failed" }
& $gcloud auth list
Write-Host "Login complete. Next:"
Write-Host "  powershell -File scripts\prod-analyze.ps1"
Write-Host "  powershell -File scripts\prod-deploy.ps1 -Service platform-api"
