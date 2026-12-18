import { t } from '../../i18n/index.js'

/**
 * Administrator bo'limlari (16.12): bosh sahifadagi plitkalar va har bir ichki sahifa tepasidagi
 * "← Bosh sahifa" paneli shu ro'yxatdan oladi. Menyuda endi alohida havolalar yo'q: hammasi bosh sahifada.
 */
export const ADMIN_GROUPS = [
  {
    title: t("Kundalik ish"),
    items: [
      { to: '/reception', icon: 'desk', label: t("Registratura"), hint: t("Bugungi qabullar, bemorni yozish") },
      { to: '/patients', icon: 'users', label: t("Bemorlar"), hint: t("Tibbiy karta, oila a'zolari") },
      { to: '/reception/cash', icon: 'cash', label: t("Kassa"), hint: t("To'lov, qaytarish, smena") },
      { to: '/lab', icon: 'flask', label: t("Laboratoriya"), hint: t("Tahlil navbati va natijalar") },
      { to: '/reception/crm', icon: 'heart', label: t("Mijozlar"), hint: t("Qayta chaqirish, eslatmalar") },
      { to: '/admin/stock', icon: 'box', label: t("Ombor"), hint: t("Dori va materiallar qoldig'i") },
      { to: '/admin/appointments', icon: 'calendar', label: t("Barcha qabullar"), hint: t("Qidiruv va filtrlar") },
      { to: '/admin/certificates', icon: 'doc', label: t("Ma'lumotnomalar"), hint: t("Berilgan hujjatlar, QR tekshiruv") },
      { to: '/queue', icon: 'screen', label: t("Navbat ekrani"), hint: t("Kutish zalidagi televizor uchun") },
    ],
  },
  {
    title: t("Boshqaruv"),
    items: [
      { to: '/admin/management', icon: 'chart', label: t("Rahbar hisoboti"), hint: t("Asosiy ko'rsatkichlar") },
      { to: '/admin/requests', icon: 'inbox', label: t("So'rovlar"), hint: t("Shifokorlarning o'zgartirish so'rovlari"), badge: 'requests' },
      { to: '/admin/finance', icon: 'wallet', label: t("Moliya"), hint: t("Tushum, maosh, smenalar, NPS") },
      { to: '/admin/stats', icon: 'pulse', label: t("Statistika"), hint: t("Qabullar, shifokorlar, sayt tashriflari") },
      { to: '/admin/audit', icon: 'list', label: t("Jurnal"), hint: t("Kim, qachon, nima qildi") },
    ],
  },
  {
    title: t("Sozlamalar"),
    items: [
      { to: '/admin/doctors', icon: 'doctor', label: t("Shifokorlar"), hint: t("Profil, jadval, ta'til") },
      { to: '/admin/services', icon: 'tag', label: t("Xizmatlar"), hint: t("Narxlar va paketlar") },
      { to: '/admin/marketing', icon: 'tag', label: t("Promo-kodlar"), hint: t("Chegirmalar") },
      { to: '/admin/specialties', icon: 'settings', label: t("Mutaxassisliklar"), hint: t("Yo'nalishlar va klinika sozlamalari") },
      { to: '/admin/users', icon: 'key', label: t("Akkauntlar"), hint: t("Xodimlar, ruxsatlar, parollar") },
      { to: '/admin/system', icon: 'server', label: t("Tizim"), hint: t("Email, zaxira nusxa, xatolar") },
    ],
  },
]

// Bosh sahifada plitkasi yo'q, lekin admin ochishi mumkin bo'lgan sahifalar
const EXTRA = [
  { to: '/profile', label: t("Profil") },
  { to: '/doctors', label: t("Shifokorlar") },
]

const ALL = [...ADMIN_GROUPS.flatMap((g) => g.items), ...EXTRA]

/**
 * Yo'l bo'yicha bo'lim: eng uzun mos prefiks. Natija: { label, to, parent?, deeper } yoki null.
 * deeper: bo'limning o'zi emas, ichidagi sahifa (masalan, /patients/12 — "Bemorlar" bo'limidagi karta).
 */
export function adminSectionFor(pathname) {
  let best = null
  for (const s of ALL) {
    if (pathname === s.to || pathname.startsWith(`${s.to}/`)) {
      if (!best || s.to.length > best.to.length) best = s
    }
  }
  if (!best) return null
  const parent = best.parent ? ALL.find((s) => s.to === best.parent) : null
  return { ...best, parent, deeper: pathname !== best.to }
}
