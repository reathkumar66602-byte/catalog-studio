#Requires -Version 5.1
<#
.SYNOPSIS
  Cashfree refund dry-run using the same env shape as prod (CASHFREE_*).

.DESCRIPTION
  Loads credentials like the platform-api container:
    CASHFREE_ENABLED, CASHFREE_ENV, CASHFREE_APP_ID, CASHFREE_SECRET_KEY, CASHFREE_API_VERSION

  Source order (first wins per key):
    1) process env
    2) catalog-studio-backend/.env
    3) repo-root /.env
    4) repo-root /.env.gcp

  Base URL:
    CASHFREE_ENV=SANDBOX → sandbox.cashfree.com (or CASHFREE_SANDBOX_BASE_URL)
    otherwise            → api.cashfree.com     (or CASHFREE_BASE_URL)

  Flow: create ₹1 PC-* order → pay/simulate when possible → createRefund.

.PARAMETER OrderId
  Skip create; refund this existing order (after you paid it).

.PARAMETER SkipRefund
  Only create the order / print payment_session_id.

.EXAMPLE
  # Prod-like: keys already in .env (same vars as VM .env.gcp)
  .\scripts\cashfree-sandbox-refund-dry-run.ps1

.EXAMPLE
  .\scripts\cashfree-sandbox-refund-dry-run.ps1 -OrderId PC-xxxxx-dry
#>
param(
    [string] $OrderId = '',
    [switch] $SkipRefund
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$backendEnv = Join-Path $root 'catalog-studio-backend\.env'

function Import-DotEnvFile([string] $path) {
    if (-not (Test-Path $path)) { return }
    Get-Content $path | ForEach-Object {
        $line = $_.Trim()
        if (-not $line -or $line.StartsWith('#')) { return }
        $eq = $line.IndexOf('=')
        if ($eq -lt 1) { return }
        $key = $line.Substring(0, $eq).Trim()
        $val = $line.Substring($eq + 1).Trim()
        if ($val.StartsWith('"') -and $val.EndsWith('"')) {
            $val = $val.Substring(1, $val.Length - 2)
        }
        if (-not [string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($key))) { return }
        Set-Item -Path "Env:$key" -Value $val
    }
}

Import-DotEnvFile $backendEnv
Import-DotEnvFile (Join-Path $root '.env')
Import-DotEnvFile (Join-Path $root '.env.gcp')

$appId = $env:CASHFREE_APP_ID
$secret = $env:CASHFREE_SECRET_KEY
$ver = if ($env:CASHFREE_API_VERSION) { $env:CASHFREE_API_VERSION } else { '2023-08-01' }
$cfEnv = if ($env:CASHFREE_ENV) { $env:CASHFREE_ENV.Trim() } else { 'PROD' }
$enabled = if ($null -ne $env:CASHFREE_ENABLED -and $env:CASHFREE_ENABLED -ne '') {
    $env:CASHFREE_ENABLED
} else { 'true' }

if ($enabled -match '^(?i)false|0|no|off$') {
    Write-Error "CASHFREE_ENABLED=$enabled — enable Cashfree like prod before dry-run."
}
if (-not $appId -or -not $secret) {
    Write-Error @"
Missing CASHFREE_APP_ID / CASHFREE_SECRET_KEY.
Add the same keys prod uses to catalog-studio-backend\.env (or set process env), e.g.:

CASHFREE_ENABLED=true
CASHFREE_ENV=PROD
CASHFREE_APP_ID=...
CASHFREE_SECRET_KEY=...
CASHFREE_API_VERSION=2023-08-01
"@
}

$isSandbox = $cfEnv -eq 'SANDBOX'
if ($isSandbox) {
    $base = if ($env:CASHFREE_SANDBOX_BASE_URL) {
        $env:CASHFREE_SANDBOX_BASE_URL.TrimEnd('/')
    } else { 'https://sandbox.cashfree.com/pg' }
} else {
    $base = if ($env:CASHFREE_BASE_URL) {
        $env:CASHFREE_BASE_URL.TrimEnd('/')
    } else { 'https://api.cashfree.com/pg' }
}

Write-Host "Cashfree dry-run env=$cfEnv base=$base apiVersion=$ver appIdLen=$($appId.Length)"

$headers = @{
    'Content-Type'    = 'application/json'
    'x-client-id'     = $appId
    'x-client-secret' = $secret
    'x-api-version'   = $ver
    'Accept'          = 'application/json'
}

function Invoke-CashfreeJson {
    param([string]$Method, [string]$Uri, [string]$Body = $null)
    try {
        if ($null -ne $Body) {
            return Invoke-RestMethod -Method $Method -Uri $Uri -Headers $headers -Body $Body
        }
        return Invoke-RestMethod -Method $Method -Uri $Uri -Headers $headers
    } catch {
        $resp = $_.Exception.Response
        if ($resp) {
            $stream = $resp.GetResponseStream()
            $reader = New-Object System.IO.StreamReader($stream)
            $errBody = $reader.ReadToEnd()
            throw "Cashfree $Method $Uri failed HTTP $([int]$resp.StatusCode): $errBody"
        }
        throw
    }
}

$amount = 1.00
$paid = $false
$sessionId = $null

if (-not $OrderId) {
    $orderId = 'PC-DRY' + [DateTimeOffset]::UtcNow.ToUnixTimeSeconds() + '-rf'
    Write-Host "1) Create order $orderId amount=$amount (prod-like PC-* prefix)"
    $createBody = @{
        order_id       = $orderId
        order_amount   = $amount
        order_currency = 'INR'
        order_note     = 'Catalog Studio refund dry-run'
        customer_details = @{
            customer_id    = 'cs_refund_dry_run'
            customer_phone = '9999999999'
            customer_email = 'refund-dry-run@catalogstudio.in'
            customer_name  = 'Refund DryRun'
        }
        order_tags = @{
            purpose = 'refund_dry_run'
            source  = 'catalog_studio_script'
        }
    } | ConvertTo-Json -Depth 5

    $order = Invoke-CashfreeJson -Method Post -Uri "$base/orders" -Body $createBody
    $OrderId = if ($order.order_id) { $order.order_id } else { $orderId }
    $sessionId = $order.payment_session_id
    Write-Host "   order_status=$($order.order_status) session=$sessionId"

    if ($isSandbox -and $sessionId) {
        Write-Host "2) Sandbox sessions pay (test card)"
        $payBody = @{
            payment_session_id = $sessionId
            payment_method     = @{
                card = @{
                    channel          = 'link'
                    card_number      = '4111111111111111'
                    card_holder_name = 'Sandbox Test'
                    card_expiry_mm   = '12'
                    card_expiry_yy   = '29'
                    card_cvv         = '123'
                }
            }
        } | ConvertTo-Json -Depth 6
        try {
            $pay = Invoke-CashfreeJson -Method Post -Uri "$base/orders/sessions" -Body $payBody
            Write-Host "   pay_status=$($pay.payment_status) cf_payment_id=$($pay.cf_payment_id)"
            if ($pay.payment_status -eq 'SUCCESS') { $paid = $true }
            if (-not $paid -and $pay.cf_payment_id) {
                Write-Host "3) Simulate payment SUCCESS"
                $simBody = @{
                    entity            = 'PAYMENTS'
                    entity_id         = "$($pay.cf_payment_id)"
                    entity_simulation = @{ payment_status = 'SUCCESS' }
                } | ConvertTo-Json -Depth 5
                $null = Invoke-CashfreeJson -Method Post -Uri "$base/simulate" -Body $simBody
                $paid = $true
            }
        } catch {
            Write-Host "   sandbox pay/simulate skipped: $($_.Exception.Message)"
        }
    } else {
        Write-Host "2) PROD: complete ₹1 payment in Cashfree checkout, then re-run:"
        Write-Host "   .\scripts\cashfree-sandbox-refund-dry-run.ps1 -OrderId $OrderId"
        if ($sessionId) {
            Write-Host "   payment_session_id=$sessionId"
        }
    }
} else {
    Write-Host "1) Using existing order $OrderId"
    try {
        $fetched = Invoke-CashfreeJson -Method Get -Uri "$base/orders/$OrderId"
        Write-Host "   order_status=$($fetched.order_status)"
        if ($fetched.order_status -eq 'PAID') { $paid = $true }
        if ($fetched.order_amount) { $amount = [double]$fetched.order_amount }
    } catch {
        Write-Host "   fetch order: $($_.Exception.Message)"
    }
}

if ($SkipRefund) {
    Write-Host "SkipRefund set — done. order_id=$OrderId"
    exit 0
}

$refundId = 'rf_' + ($OrderId -replace '[^A-Za-z0-9_-]', '').Substring(0, [Math]::Min(32, ($OrderId -replace '[^A-Za-z0-9_-]', '').Length))
Write-Host "4) Create refund refund_id=$refundId amount=$amount"
$refundBody = @{
    refund_amount = $amount
    refund_id     = $refundId
    refund_note   = 'Prod-like paid-reject dry-run'
    refund_speed  = 'STANDARD'
} | ConvertTo-Json

try {
    $refund = Invoke-CashfreeJson -Method Post -Uri "$base/orders/$OrderId/refunds" -Body $refundBody
    Write-Host "PASS createRefund status=$($refund.refund_status) cf_refund_id=$($refund.cf_refund_id)"
    Write-Host ($refund | ConvertTo-Json -Depth 5)
    exit 0
} catch {
    Write-Host "FAIL $($_.Exception.Message)"
    if (-not $paid -and -not $isSandbox) {
        Write-Host "Order not PAID yet. Pay the ₹1 checkout, then:"
        Write-Host "  .\scripts\cashfree-sandbox-refund-dry-run.ps1 -OrderId $OrderId"
    }
    exit 1
}
