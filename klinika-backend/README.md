# Klinika — shifokor qabuliga onlayn yozilish tizimi (backend)

Bemorlar shifokorni tanlab bo'sh vaqtga yoziladi, shifokorlar o'z jadvali va qabullarini boshqaradi,
admin shifokorlar va mutaxassisliklarni boshqaradi.

**Stek:** Java 21, Spring Boot 3, Spring Security (JWT), Spring Data JPA, PostgreSQL 16, Flyway,
Testcontainers, Docker, Swagger (OpenAPI).

## Arxitektura

```
React (Vite) SPA  ──REST/JSON + JWT──►  Spring Boot API  ──►  PostgreSQL
                                        ├─ Security filtri (JWT, rollar)
                                        ├─ Controller (REST endpointlar)
                                        ├─ Service (biznes logika)
                                        └─ Repository (Spring Data JPA)
```

Kod funksiya bo'yicha paketlarga bo'lingan: `auth`, `user`, `doctor`, `specialty`, `schedule`, `appointment`,
umumiy qismlar `common`, `config`, `security` da.

## Ishga tushirish

### 1-usul: hammasi Docker'da (eng oson)

```bash
docker compose up --build
```

### 2-usul: baza Docker'da, ilova IDE'dan (ishlab chiqish uchun qulay)

```bash
docker compose up -d db
mvn spring-boot:run
```

So'ng oching: **http://localhost:8080/swagger-ui.html**

### Tayyor akkauntlar (faqat lokal muhit uchun)

| Rol    | Email                       | Parol        |
|--------|-----------------------------|--------------|
| Admin  | admin@klinika.uz            | Admin12345   |
| Doctor | aziz.karimov@klinika.uz     | Doctor12345  |
| Doctor | malika.yusupova@klinika.uz  | Doctor12345  |
| Doctor | bobur.rahimov@klinika.uz    | Doctor12345  |

Bemor akkauntini `POST /api/auth/register` orqali yarating. Swagger'da `login` qilib, olingan tokenni
**Authorize** tugmasiga qo'ying.

## API

| Kim     | Metod va manzil                                  | Vazifasi                                   |
|---------|--------------------------------------------------|--------------------------------------------|
| Hamma   | `POST /api/auth/register`, `POST /api/auth/login` | Ro'yxatdan o'tish, kirish (JWT qaytadi)    |
| Hamma   | `GET /api/specialties`                           | Mutaxassisliklar                           |
| Hamma   | `GET /api/doctors?specialtyId=&q=&page=&size=`   | Shifokorlar (filtr, qidiruv, sahifalash)   |
| Hamma   | `GET /api/doctors/{id}`                          | Shifokor profili va ish kunlari            |
| Hamma   | `GET /api/doctors/{id}/slots?date=2026-11-12`    | Shu kundagi bo'sh vaqtlar                  |
| Kirgan  | `GET /api/me`, `PUT /api/me`                     | O'z profilini ko'rish va tahrirlash        |
| Bemor   | `POST /api/appointments`                         | Qabulga yozilish                           |
| Bemor   | `GET /api/appointments/my?scope=upcoming\|past`  | Mening qabullarim                          |
| Bemor   | `PATCH /api/appointments/{id}/cancel`            | Bekor qilish (kamida 2 soat oldin)         |
| Shifokor| `GET /api/doctor/appointments?from=&to=`         | Bugungi / haftalik qabullar                |
| Shifokor| `PATCH /api/doctor/appointments/{id}/confirm`    | Tasdiqlash                                 |
| Shifokor| `PATCH /api/doctor/appointments/{id}/complete`   | "O'tkazildi" deb belgilash                 |
| Shifokor| `PATCH /api/doctor/appointments/{id}/no-show`    | Bemor kelmadi                              |
| Shifokor| `GET/PUT /api/doctor/schedule`                   | Haftalik ish jadvali                       |
| Admin   | `GET/POST/PUT/DELETE /api/admin/doctors`         | Shifokorlarni boshqarish                   |
| Admin   | `POST/PUT/DELETE /api/admin/specialties`         | Mutaxassisliklarni boshqarish              |
| Admin   | `GET /api/admin/appointments?date=&doctorId=&status=` | Barcha qabullar, filtr bilan          |

## Muhim texnik qarorlar

**Ikki marta band qilishning oldini olish.** Service darajasidagi tekshiruv bir vaqtda kelgan ikki so'rovni
to'xtata olmaydi: ikkalasi ham "bo'sh" deb ko'rib, ikkalasi ham yozib qo'yadi. Shuning uchun asosiy himoya
PostgreSQL'ning `EXCLUDE USING gist` cheklovida: bitta shifokorda bekor qilinmagan ikki qabulning vaqt
oraliqlari kesisha olmaydi. Baza ikkinchi yozuvni rad etadi, ilova esa uni `409 Conflict` ga aylantiradi.
`AppointmentBookingIntegrationTest` 8 ta parallel so'rov bilan buni tekshiradi: faqat bittasi muvaffaqiyatli.

**Bo'sh vaqtlar saqlanmaydi, hisoblanadi.** Ish jadvali (`working_hours`) bo'yicha barcha slotlar olinadi,
band qilinganlari va o'tib ketganlari olib tashlanadi.

**Vaqt zonasi.** Barcha vaqtlar klinika zonasida (`Asia/Tashkent`) hisoblanadi. "Hozir" vaqti `Clock` bean
orqali olinadi, shuning uchun server qaysi zonada turishidan qat'i nazar qoidalar to'g'ri ishlaydi.

**Qabul holatlari:** `PENDING → CONFIRMED → COMPLETED / NO_SHOW`, istalgan faol holatdan `CANCELLED`.

**Shifokorni o'chirish** aslida faolsizlantirish: tarix saqlanadi, akkaunt bloklanadi, kelgusi qabullar
bekor qilinadi.

**Yagona xato formati:**

```json
{
  "timestamp": "2026-11-09T10:15:30Z",
  "status": 409,
  "error": "Conflict",
  "message": "Bu vaqt allaqachon band",
  "path": "/api/appointments"
}
```

## Testlar

```bash
mvn test        # Docker ishlab turishi kerak (Testcontainers haqiqiy PostgreSQL ko'taradi)
```

## Muhit o'zgaruvchilari

`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` (base64, kamida 32 bayt), `JWT_EXPIRATION_MINUTES`,
`CORS_ORIGINS`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `DEMO_DATA`.
Productionda `JWT_SECRET` va `ADMIN_PASSWORD` ni albatta o'zgartiring va `DEMO_DATA=false` qiling.
