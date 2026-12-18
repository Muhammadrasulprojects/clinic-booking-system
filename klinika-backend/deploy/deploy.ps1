# Yangi versiyani o'rnatish, bitta buyruq bilan (16.6):
#   cd C:\Users\user\Desktop\Clinic\klinika-backend
#   powershell -ExecutionPolicy Bypass -File deploy\deploy.ps1
#
# Bajaradigan ishlari:
#   1) .env bormi? Yo'q bo'lsa, zaxiradan tiklaydi (zip'ni ochganda .env yo'qolib qolishi mumkin).
#   2) Bor bo'lsa, .env dan zaxira nusxa oladi.
#   3) Saytni qayta yig'adi va ishga tushiradi.
#   4) API haqiqatan ishga tushganini kutib, versiyasini ko'rsatadi.
param(
    [string]$Backup = "$env:USERPROFILE\Desktop\baxamed-env-zaxira.txt"
)
$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
$compose = @('compose', '-f', 'docker-compose.prod.yml', '--profile', 'tunnel')

if (-not (Test-Path .env)) {
    if (Test-Path $Backup) {
        Copy-Item $Backup .env
        Write-Host ".env yo'q edi: zaxiradan tiklandi ($Backup)" -ForegroundColor Yellow
    } else {
        Write-Host ".env ham, zaxirasi ham topilmadi. gen-env.ps1 ni ISHLATMANG (baza paroli mos kelmay qoladi)." -ForegroundColor Red
        Write-Host "Eski .env nusxasini toping va klinika-backend papkasiga .env nomi bilan qo'ying." -ForegroundColor Red
        exit 1
    }
} else {
    Copy-Item .env $Backup -Force
    Write-Host ".env zaxirasi yangilandi: $Backup"
}

Write-Host "Yig'ilmoqda (bir necha daqiqa)..."
& docker @compose up -d --build
if ($LASTEXITCODE -ne 0) {
    Write-Host "Yig'ishda xato. Sayt eski versiyada ishlashda davom etadi. Yuqoridagi xato matnini yuboring." -ForegroundColor Red
    exit 1
}

Write-Host "API ishga tushishini kutyapmiz..."
for ($i = 0; $i -lt 36; $i++) {
    Start-Sleep -Seconds 5
    # Tunnel rejimida sayt kompyuterning 80-portiga chiqmaydi: API'ni konteyner ichidan so'raymiz.
    # API hali ishga tushmagan bo'lsa wget xato yozadi: PowerShell 5.1 buni (ErrorActionPreference=Stop bilan)
    # skriptni to'xtatuvchi xato deb biladi, shuning uchun shu qismda xatolarni yutamiz va yana kutamiz.
    $raw = $null
    $ErrorActionPreference = 'Continue'
    try {
        $raw = & docker @compose exec -T api wget -qO- http://localhost:8080/api/version 2>$null
    } catch {
        $raw = $null
    }
    $ErrorActionPreference = 'Stop'
    if ($LASTEXITCODE -eq 0 -and $raw) {
        $v = $raw | ConvertFrom-Json
        Write-Host ("Tayyor: versiya {0}, baza V{1}. https://baxamed.uz ni oching." -f $v.version, $v.schema) -ForegroundColor Green
        exit 0
    }
}
Write-Host "API 3 daqiqada javob bermadi. Logni ko'ring:" -ForegroundColor Red
& docker @compose logs api --tail 60
exit 1
