// Sana va matn bilan ishlash. Backend vaqtni klinika vaqti bo'yicha "2026-11-10T10:00:00" ko'rinishida
// beradi, shuning uchun uni vaqt zonasiga aylantirmasdan, matn sifatida o'qiymiz.

import { getLang, t } from '../i18n/index.js'

const MONTHS = ['yanvar', 'fevral', 'mart', 'aprel', 'may', 'iyun', 'iyul', 'avgust', 'sentabr', 'oktabr', 'noyabr', 'dekabr']
const MONTHS_RU = ['января', 'февраля', 'марта', 'апреля', 'мая', 'июня', 'июля', 'августа', 'сентября', 'октября', 'ноября', 'декабря']
const WEEKDAYS = ['Yakshanba', 'Dushanba', 'Seshanba', 'Chorshanba', 'Payshanba', 'Juma', 'Shanba']
const WEEKDAYS_SHORT = ['Ya', 'Du', 'Se', 'Ch', 'Pa', 'Ju', 'Sh']
const WEEKDAYS_SHORT_RU = ['Вс', 'Пн', 'Вт', 'Ср', 'Чт', 'Пт', 'Сб']
const MONTHS_EN = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December']
const WEEKDAYS_SHORT_EN = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']

// Label'lar t() bilan: bu modul til lug'ati yuklangandan keyin baholanadi (main.jsx), shuning uchun to'g'ri tilda.

export const DAYS_OF_WEEK = [
  { key: 'MONDAY', label: t('Dushanba') },
  { key: 'TUESDAY', label: t('Seshanba') },
  { key: 'WEDNESDAY', label: t('Chorshanba') },
  { key: 'THURSDAY', label: t('Payshanba') },
  { key: 'FRIDAY', label: t('Juma') },
  { key: 'SATURDAY', label: t('Shanba') },
  { key: 'SUNDAY', label: t('Yakshanba') },
]

const JS_DAY_TO_KEY = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY']

const pad = (n) => String(n).padStart(2, '0')

/** Date -> "2026-11-10" (brauzerning mahalliy sanasi bo'yicha). */
export function toISODate(date) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

/** "2026-11-10" yoki "2026-11-10T10:00:00" -> mahalliy Date. */
export function parseLocal(value) {
  const [datePart, timePart = '00:00'] = value.split('T')
  const [y, m, d] = datePart.split('-').map(Number)
  const [hh, mm] = timePart.split(':').map(Number)
  return new Date(y, m - 1, d, hh, mm)
}

export function addDays(date, days) {
  const copy = new Date(date)
  copy.setDate(copy.getDate() + days)
  return copy
}

/** Shu haftaning dushanbasi. */
export function startOfWeek(date) {
  const day = date.getDay() === 0 ? 7 : date.getDay()
  return addDays(date, 1 - day)
}

export function dayKey(date) {
  return JS_DAY_TO_KEY[date.getDay()]
}

export function weekdayShort(date) {
  const lang = getLang()
  return (lang === 'ru' ? WEEKDAYS_SHORT_RU : lang === 'en' ? WEEKDAYS_SHORT_EN : WEEKDAYS_SHORT)[date.getDay()]
}

export function weekday(date) {
  return t(WEEKDAYS[date.getDay()])
}

/** "10:00" */
export function formatTime(value) {
  return value.split('T')[1]?.slice(0, 5) ?? value.slice(0, 5)
}

/** "10-noyabr" */
export function formatDayMonth(value) {
  const d = typeof value === 'string' ? parseLocal(value) : value
  const lang = getLang()
  if (lang === 'ru') return `${d.getDate()} ${MONTHS_RU[d.getMonth()]}`
  if (lang === 'en') return `${d.getDate()} ${MONTHS_EN[d.getMonth()]}`
  return `${d.getDate()}-${MONTHS[d.getMonth()]}`
}

/** "Seshanba, 10-noyabr" */
export function formatLongDate(value) {
  const d = typeof value === 'string' ? parseLocal(value) : value
  return `${weekday(d)}, ${formatDayMonth(d)}`
}

/** "10-noyabr, 10:00" */
/** "10-noyabr 2026": yil bilan (yaroqlilik muddati kabi uzoq sanalar uchun) */
export function formatDate(value) {
  const d = typeof value === 'string' ? parseLocal(value) : value
  return `${formatDayMonth(d)} ${d.getFullYear()}`
}

export function formatDateTime(value) {
  return `${formatDayMonth(value)}, ${formatTime(value)}`
}

export function initials(fullName = '') {
  return fullName.split(' ').filter(Boolean).slice(0, 2).map((p) => p[0]).join('').toUpperCase()
}

export const STATUS = {
  PENDING: { label: t('Tasdiq kutilmoqda'), tone: 'pending' },
  CONFIRMED: { label: t('Tasdiqlangan'), tone: 'confirmed' },
  COMPLETED: { label: t("O'tkazildi"), tone: 'done' },
  CANCELLED: { label: t('Bekor qilingan'), tone: 'muted' },
  NO_SHOW: { label: t('Kelmadi'), tone: 'danger' },
}

export const isActiveStatus = (status) => status === 'PENDING' || status === 'CONFIRMED'

/** Har bir rol tizimga kirgandan keyin ochiladigan sahifa. */
export function homeFor(role) {
  if (role === 'DOCTOR') return '/doctor'
  if (role === 'ADMIN') return '/admin'
  if (role === 'RECEPTIONIST') return '/reception'
  if (role === 'LABORANT') return '/lab'
  if (role === 'CASHIER') return '/reception/cash'
  if (role === 'WAREHOUSE') return '/reception/stock'
  return '/my/appointments'
}

/** "2026-11-10" sanasi dam olish davrlaridan biriga tushadimi. ISO sanalarni matn sifatida solishtirish mumkin. */
export function isInRanges(isoDate, ranges = []) {
  return ranges.some((r) => r.startDate <= isoDate && isoDate <= r.endDate)
}

/** "10-noyabr" yoki "10-noyabr – 14-noyabr" */
export function formatRange(startDate, endDate) {
  return startDate === endDate ? formatDayMonth(startDate) : `${formatDayMonth(startDate)} – ${formatDayMonth(endDate)}`
}

/** 150000 -> "150 000 so'm" */
export function formatMoney(value) {
  if (value === null || value === undefined) return ''
  const n = Math.round(Number(value))
  if (n === 0) return t('Bepul')
  return `${String(n).replace(/\B(?=(\d{3})+(?!\d))/g, ' ')} ${t("so'm")}`
}

/** 90 -> "1 soat 30 daqiqa" */
export function formatDuration(minutes) {
  if (minutes < 60) return `${minutes} ${t('daqiqa')}`
  const h = Math.floor(minutes / 60)
  const m = minutes % 60
  return m ? `${h} ${t('soat')} ${m} ${t('daqiqa')}` : `${h} ${t('soat')}`
}

/** "2019-05-14" -> "7 yosh" */
export function formatAge(birthDate) {
  const b = parseLocal(birthDate)
  const now = new Date()
  let years = now.getFullYear() - b.getFullYear()
  if (now.getMonth() < b.getMonth() || (now.getMonth() === b.getMonth() && now.getDate() < b.getDate())) years--
  if (years < 1) return t('1 yoshgacha')
  if (getLang() === 'ru') return `${years} ${ruYears(years)}`
  if (getLang() === 'en') return `${years} ${years === 1 ? 'year' : 'years'} old`
  return `${years} yosh`
}

function ruYears(n) {
  const mod10 = n % 10
  const mod100 = n % 100
  if (mod10 === 1 && mod100 !== 11) return 'год'
  if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) return 'года'
  return 'лет'
}

/** 1536000 -> "1.5 MB" */
export function formatSize(bytes) {
  if (bytes < 1024 * 1024) return `${Math.max(1, Math.round(bytes / 1024))} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

export const RELATIONS = [
  { key: 'CHILD', label: t('Farzand') },
  { key: 'PARENT', label: t('Ota-ona') },
  { key: 'SPOUSE', label: t("Turmush o'rtog'i") },
  { key: 'OTHER', label: t('Boshqa yaqin') },
]

export const relationLabel = (key) => t(RELATIONS.find((r) => r.key === key)?.label ?? key)

/** 12 -> "12 yillik tajriba" / "стаж 12 лет" */
export function experience(years) {
  if (getLang() === 'ru') return `стаж ${years} ${ruYears(years)}`
  if (getLang() === 'en') return `${years} ${years === 1 ? 'year' : 'years'} of experience`
  return `${years} yillik tajriba`
}

/** Pul summasi, 0 ham "0 so'm" ko'rinishida (formatMoney 0 ni "Bepul" deydi: bu narx uchun). */
export function formatSum(value) {
  const n = Math.round(Number(value ?? 0))
  return `${String(n).replace(/\B(?=(\d{3})+(?!\d))/g, ' ')} ${t("so'm")}`
}

export const PAYMENT_METHODS = { CASH: t('Naqd'), CARD: t('Karta'), TRANSFER: t("O'tkazma"), PACKAGE: t('Paket') }
/** Kassada tanlanadigan usullar. "Paket" faqat eski to'lovlarni ko'rsatish uchun qolgan. */
export const MANUAL_METHODS = Object.entries(PAYMENT_METHODS).filter(([k]) => k !== 'PACKAGE')

export const INVOICE_STATUS = {
  UNPAID: { label: t("To'lanmagan"), tone: 'danger' },
  PARTIAL: { label: t('Qisman to\'langan'), tone: 'pending' },
  PAID: { label: t("To'langan"), tone: 'confirmed' },
  CANCELLED: { label: t('Bekor qilingan'), tone: 'muted' },
}

export const ORDER_STATUS = {
  ORDERED: { label: t('Kutilmoqda'), tone: 'pending' },
  IN_PROGRESS: { label: t('Bajarilmoqda'), tone: 'pending' },
  DONE: { label: t('Tayyor'), tone: 'confirmed' },
  CANCELLED: { label: t('Bekor qilingan'), tone: 'muted' },
}

/** Shu oyning birinchi kuni, "YYYY-MM-DD". */
export function monthStart() {
  const d = new Date()
  return toISODate(new Date(d.getFullYear(), d.getMonth(), 1))
}

/** Rollar nomi (menyu, jurnal, akkauntlar sahifasi uchun bitta joy). */
export const ROLE_LABELS = {
  PATIENT: t("Bemor"),
  DOCTOR: t("Shifokor"),
  ADMIN: t("Administrator"),
  RECEPTIONIST: t("Registrator"),
  LABORANT: t("Laborant"),
  CASHIER: t("Kassir"),
  WAREHOUSE: t("Omborchi"),
}
