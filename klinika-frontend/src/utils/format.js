// Sana va matn bilan ishlash. Backend vaqtni klinika vaqti bo'yicha "2026-11-10T10:00:00" ko'rinishida
// beradi, shuning uchun uni vaqt zonasiga aylantirmasdan, matn sifatida o'qiymiz.

import { getLang, t } from '../i18n/index.js'

const MONTHS = ['yanvar', 'fevral', 'mart', 'aprel', 'may', 'iyun', 'iyul', 'avgust', 'sentabr', 'oktabr', 'noyabr', 'dekabr']
const MONTHS_RU = ['января', 'февраля', 'марта', 'апреля', 'мая', 'июня', 'июля', 'августа', 'сентября', 'октября', 'ноября', 'декабря']
const WEEKDAYS = ['Yakshanba', 'Dushanba', 'Seshanba', 'Chorshanba', 'Payshanba', 'Juma', 'Shanba']
const WEEKDAYS_SHORT = ['Ya', 'Du', 'Se', 'Ch', 'Pa', 'Ju', 'Sh']
const WEEKDAYS_SHORT_RU = ['Вс', 'Пн', 'Вт', 'Ср', 'Чт', 'Пт', 'Сб']

// Eslatma: bu fayldagi label'lar o'zbekcha saqlanadi, ekranga chiqarishda t(label) orqali tarjima qilinadi.

export const DAYS_OF_WEEK = [
  { key: 'MONDAY', label: 'Dushanba' },
  { key: 'TUESDAY', label: 'Seshanba' },
  { key: 'WEDNESDAY', label: 'Chorshanba' },
  { key: 'THURSDAY', label: 'Payshanba' },
  { key: 'FRIDAY', label: 'Juma' },
  { key: 'SATURDAY', label: 'Shanba' },
  { key: 'SUNDAY', label: 'Yakshanba' },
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
  return (getLang() === 'ru' ? WEEKDAYS_SHORT_RU : WEEKDAYS_SHORT)[date.getDay()]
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
  return getLang() === 'ru' ? `${d.getDate()} ${MONTHS_RU[d.getMonth()]}` : `${d.getDate()}-${MONTHS[d.getMonth()]}`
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
  PENDING: { label: 'Kutilmoqda', tone: 'pending' },
  CONFIRMED: { label: 'Tasdiqlangan', tone: 'confirmed' },
  COMPLETED: { label: "O'tkazildi", tone: 'done' },
  CANCELLED: { label: 'Bekor qilingan', tone: 'muted' },
  NO_SHOW: { label: 'Kelmadi', tone: 'danger' },
}

export const isActiveStatus = (status) => status === 'PENDING' || status === 'CONFIRMED'

/** Har bir rol tizimga kirgandan keyin ochiladigan sahifa. */
export function homeFor(role) {
  if (role === 'DOCTOR') return '/doctor'
  if (role === 'ADMIN') return '/admin/stats'
  if (role === 'RECEPTIONIST') return '/reception'
  if (role === 'LABORANT') return '/lab'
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
  return getLang() === 'ru' ? `${years} ${ruYears(years)}` : `${years} yosh`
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
  { key: 'CHILD', label: 'Farzand' },
  { key: 'PARENT', label: 'Ota-ona' },
  { key: 'SPOUSE', label: "Turmush o'rtog'i" },
  { key: 'OTHER', label: 'Boshqa yaqin' },
]

export const relationLabel = (key) => t(RELATIONS.find((r) => r.key === key)?.label ?? key)

/** 12 -> "12 yillik tajriba" / "стаж 12 лет" */
export function experience(years) {
  return getLang() === 'ru' ? `стаж ${years} ${ruYears(years)}` : `${years} yillik tajriba`
}

/** Pul summasi, 0 ham "0 so'm" ko'rinishida (formatMoney 0 ni "Bepul" deydi: bu narx uchun). */
export function formatSum(value) {
  const n = Math.round(Number(value ?? 0))
  return `${String(n).replace(/\B(?=(\d{3})+(?!\d))/g, ' ')} ${t("so'm")}`
}

export const PAYMENT_METHODS = { CASH: 'Naqd', CARD: 'Karta', TRANSFER: "O'tkazma" }

export const INVOICE_STATUS = {
  UNPAID: { label: "To'lanmagan", tone: 'danger' },
  PARTIAL: { label: 'Qisman to\'langan', tone: 'pending' },
  PAID: { label: "To'langan", tone: 'confirmed' },
  CANCELLED: { label: 'Bekor qilingan', tone: 'muted' },
}

export const ORDER_STATUS = {
  ORDERED: { label: 'Kutilmoqda', tone: 'pending' },
  IN_PROGRESS: { label: 'Bajarilmoqda', tone: 'pending' },
  DONE: { label: 'Tayyor', tone: 'confirmed' },
  CANCELLED: { label: 'Bekor qilingan', tone: 'muted' },
}

/** Shu oyning birinchi kuni, "YYYY-MM-DD". */
export function monthStart() {
  const d = new Date()
  return toISODate(new Date(d.getFullYear(), d.getMonth(), 1))
}
