# Klinika — frontend (React + Vite)

BaxaMed klinikasi uchun veb-interfeys: shifokorni tanlash, bo'sh vaqtga yozilish, shifokor va admin panellari.
Backend: `klinika-backend` (Spring Boot).

**Stek:** React 18, React Router 6, Vite 5, oddiy CSS (kutubxonasiz dizayn tizimi), Fetch API.

## Ishga tushirish

Kerak: Node.js 18 yoki undan yangi, ishlab turgan backend (`http://localhost:8080`).

```bash
npm install
npm run dev
```

So'ng oching: http://localhost:5173

Vite `/api` so'rovlarini avtomatik `http://localhost:8080` ga yo'naltiradi (`vite.config.js`),
shuning uchun alohida sozlash kerak emas.

## Sahifalar

| Kim       | Sahifa                                  | Manzil                 |
|-----------|-----------------------------------------|------------------------|
| Hamma     | Bosh sahifa, mutaxassisliklar           | `/`                    |
| Hamma     | Shifokorlar (qidiruv, filtr, sahifalash) | `/doctors`            |
| Hamma     | Shifokor profili va qabulga yozilish    | `/doctors/:id`         |
| Hamma     | Kirish, ro'yxatdan o'tish               | `/login`, `/register`  |
| Bemor     | Mening qabullarim, bekor qilish         | `/my/appointments`     |
| Shifokor  | Bugungi va haftalik qabullar            | `/doctor`              |
| Shifokor  | Ish jadvali                             | `/doctor/schedule`     |
| Admin     | Barcha qabullar (filtrlar)              | `/admin/appointments`  |
| Admin     | Shifokorlarni boshqarish                | `/admin/doctors`       |
| Admin     | Mutaxassisliklar                        | `/admin/specialties`   |

## Tuzilishi

```
src/
  api/          client.js (token, xatolar), endpoints.js (har bir endpoint uchun funksiya)
  auth/         AuthContext (kirgan foydalanuvchi), RequireRole (rolga qarab himoya)
  components/   Layout, Modal, Field, Pagination va boshqa umumiy qismlar
  hooks/        useLoad (yuklash, xato, qayta yuklash)
  pages/        sahifalar: umumiy, patient/, doctor/, admin/
  utils/        sana formatlash, holat nomlari
  index.css     dizayn tizimi (ranglar, shrift, komponent uslublari)
```

## Ikki til (o'zbek, rus)

`src/i18n/`: `t("O'zbekcha matn")` funksiyasi. Kalit sifatida o'zbekcha matnning o'zi ishlatiladi, ruscha tarjimasi
`ru.js` lug'atida. Tarjimasi yo'q matn o'zbekcha ko'rsatiladi, shuning uchun ekranda hech qachon "kalit" chiqmaydi.
Hozir bemor ko'radigan sahifalar tarjima qilingan; shifokor, registrator va admin panellari o'zbek tilida.

## Texnik qarorlar

- **Token** `localStorage` da saqlanadi. Sahifa yangilanganda `/api/me` orqali foydalanuvchi qayta olinadi.
  Server 401 qaytarsa (token eskirgan), foydalanuvchi avtomatik tizimdan chiqariladi.
- **Rollar bo'yicha himoya** `RequireRole` komponentida. Bu faqat qulaylik uchun: haqiqiy tekshiruv backendda.
- **Filtrlar URL'da saqlanadi** (`/doctors?specialtyId=2&q=Karimov`), shuning uchun havolani ulashish mumkin.
- **Vaqt.** Backend vaqtni klinika vaqti bo'yicha matn ko'rinishida beradi (`2026-11-10T10:00:00`),
  frontend uni vaqt zonasiga aylantirmasdan ko'rsatadi.
- **Xatolar** backenddagi yagona formatdan olinadi: umumiy xabar `Alert` da, maydon xatolari har bir input ostida.

## Production uchun yig'ish

```bash
npm run build   # natija: dist/ papkasi
```
