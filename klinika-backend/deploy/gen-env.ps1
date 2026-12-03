# Windows uchun: .env faylini tasodifiy kuchli parollar bilan yaratadi (deploy/gen-env.sh bilan bir xil).
# Ishlatish (PowerShell, klinika-backend papkasida):
#   powershell -ExecutionPolicy Bypass -File deploy\gen-env.ps1 baxamed.uz
param([string]$Domain = "baxamed.uz", [string]$Email = "")
$ErrorActionPreference = "Stop"
if (-not $Email) { $Email = "admin@$Domain" }
$envPath = Join-Path (Get-Location) ".env"
if (Test-Path $envPath) {
    Write-Host ".env allaqachon bor. Eski parollar yo'qolmasligi uchun ustidan yozilmadi."
    Write-Host "Qaytadan yaratish kerak bo'lsa, avval uni boshqa nomga o'zgartiring."
    exit 1
}
$chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
function Rand([int]$n) {
    $bytes = New-Object byte[] $n
    $rng.GetBytes($bytes)
    -join ($bytes | ForEach-Object { $chars[$_ % $chars.Length] })
}
$adminPass = "Bx-" + (Rand 14)
$lines = @(
    "# BaxaMed production sozlamalari. Bu faylni hech kimga bermang va git'ga qo'shmang.",
    "DOMAIN=$Domain",
    "ACME_EMAIL=$Email",
    "",
    "DB_PASSWORD=$(Rand 32)",
    "JWT_SECRET=$(Rand 64)",
    "",
    "# Birinchi ishga tushganda yaratiladigan admin. Kirgach parolni almashtiring va 2 bosqichli kirishni yoqing.",
    "ADMIN_EMAIL=admin@$Domain",
    "ADMIN_PASSWORD=$adminPass",
    "",
    "# true: namunaviy shifokorlar va demo xodimlar (portfolio uchun). Haqiqiy klinika uchun: false",
    "DEMO_DATA=true",
    "",
    "# Email hozircha o'chiq (yoqish: MAIL_ENABLED=true va SMTP ma'lumotlari)",
    "MAIL_ENABLED=false",
    "MAIL_HOST=",
    "MAIL_PORT=587",
    "MAIL_USERNAME=",
    "MAIL_PASSWORD=",
    "MAIL_FROM=BaxaMed klinikasi <no-reply@$Domain>",
    "",
    "# @BotFather bergan token (ixtiyoriy)",
    "TELEGRAM_BOT_TOKEN=",
    "",
    "# Admin parolini unutsangiz: true qilib qayta ishga tushiring, kirgach yana false qiling",
    "RESET_ADMIN_PASSWORD=false",
    "",
    "# Cloudflare bergan tunnel tokeni (deploy/HOME-TUNNEL.md, 3-qadam)",
    "TUNNEL_TOKEN="
)
# UTF-8 (BOM'siz) va LF: Docker .env faylini shunday to'g'ri o'qiydi
[System.IO.File]::WriteAllText($envPath, ($lines -join "`n") + "`n", (New-Object System.Text.UTF8Encoding($false)))
Write-Host ".env yaratildi."
Write-Host "Admin: admin@$Domain  parol: $adminPass"
Write-Host "Parolni hozir xavfsiz joyga yozib oling (u .env faylida ham bor)."
