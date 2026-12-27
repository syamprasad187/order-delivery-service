# Plays the role of the payment provider: sends a signed payment.succeeded webhook.
# Usage: .\scripts\send-payment.ps1 -OrderId <id> -Amount 250.50
param(
    [Parameter(Mandatory)] [guid] $OrderId,
    [Parameter(Mandatory)] [decimal] $Amount,
    [string] $EventId = "evt_$([guid]::NewGuid().ToString('N'))",
    [string] $BaseUrl = "http://localhost:8080",
    [string] $Secret = "whsec_aiopen_r2_test"
)

$ErrorActionPreference = "Stop"

$amountText = $Amount.ToString([cultureinfo]::InvariantCulture)
$body = '{"id":"' + $EventId + '","type":"payment.succeeded","data":{"order_id":"' + $OrderId + '","amount":' + $amountText + '}}'
$timestamp = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()

$hmac = [Security.Cryptography.HMACSHA256]::new([Text.Encoding]::UTF8.GetBytes($Secret))
$hash = $hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes("$timestamp.$body"))
$signature = [BitConverter]::ToString($hash).Replace("-", "").ToLowerInvariant()

Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/payments/webhook" -ContentType "application/json" `
    -Headers @{ "X-Signature" = "t=$timestamp,v1=$signature" } -Body $body
