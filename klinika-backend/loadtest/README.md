# Yuklama sinovi (k6)

`k6-load.js` bir vaqtda uch xil foydalanuvchini taqlid qiladi:

| Guruh | Soni | Nima qiladi |
|---|---|---|
| Mehmonlar | 30 → 60 | shifokorlar ro'yxati, profil, bo'sh vaqtlar |
| Bemorlar | 20 | qabullarim, tibbiy karta, sog'liq profili, taklif kodi |
| Administrator | 2 | rahbar hisoboti, moliya hisoboti, statistika |

O'tish sharti: xatolar 1% dan kam, ochiq sahifalar 95% hollarda 0,3 s ichida, bemor sahifalari 0,4 s ichida,
og'ir hisobotlar 2 s ichida. Shart bajarilmasa, k6 oxirida qizil `✗` ko'rsatadi.

## Ishga tushirish (Windows PowerShell)

1. Bitta kompyuterdan minglab so'rov ketadi, shuning uchun so'rovlar chastotasi cheklovini vaqtincha o'chiramiz:
   ```powershell
   cd C:\Users\user\Desktop\Clinic\klinika-backend
   $env:RATE_LIMIT_ENABLED="false"; docker compose up -d --build
   ```
2. Sinovni k6 konteynerida ishga tushiring (k6 o'rnatish shart emas):
   ```powershell
   Get-Content loadtest\k6-load.js | docker run --rm -i -e BASE_URL=http://host.docker.internal:8080 grafana/k6:0.54.0 run -
   ```
   Ko'proq yuklama: `-e SCALE=3` (uch baravar ko'p foydalanuvchi).
3. Tugagach, cheklovni qaytaring:
   ```powershell
   $env:RATE_LIMIT_ENABLED="true"; docker compose up -d
   ```

Natijada eng muhimi: `http_req_duration` (p(95)), `http_req_failed` va `checks`.
Sinov bemorlari `loadtest-...@test.uz` nomi bilan yaratiladi. Kerak bo'lmasa, admin "Akkauntlar" bo'limida o'chiradi.

## Cheklovning o'zini tekshirish

Cheklov yoqiq holatda 1 daqiqada 20 dan ortiq kirish urinishi `429 Juda ko'p so'rov` javobini oladi:
```powershell
1..25 | % { (Invoke-WebRequest -Method Post -Uri http://localhost:8080/api/auth/login -ContentType 'application/json' -Body '{"email":"x@x.uz","password":"x"}' -SkipHttpErrorCheck).StatusCode }
```
