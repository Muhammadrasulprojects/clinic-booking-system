import { t } from '../i18n/index.js'

// 16.13: O'zbekiston telefon raqami. Qoidalar backenddagi Phones.java bilan bir xil:
// +998 dan keyin operator yoki hudud kodi, jami 12 raqam, "000 00 00" kabi soxta raqamlar emas.
const CODES = new Set([
  '20', '33', '50', '55', '77', '88', '90', '91', '93', '94', '95', '97', '98', '99',
  '61', '62', '65', '66', '67', '69', '70', '71', '72', '73', '74', '75', '76', '78', '79',
])

/** Faqat raqamlar, 998 bilan (9 raqam kiritilgan bo'lsa 998 qo'shiladi). */
export function phoneDigits(raw) {
  let d = String(raw ?? '').replace(/\D/g, '')
  if (d.length === 9) d = `998${d}`
  return d
}

/** To'liq va to'g'ri raqammi. */
export function isValidPhone(raw) {
  const s = String(raw ?? '').trim()
  if (!/^\+?[0-9 ()-]{9,24}$/.test(s)) return false
  const d = phoneDigits(s)
  if (d.length !== 12 || !d.startsWith('998') || !CODES.has(d.slice(3, 5))) return false
  return new Set(d.slice(5)).size > 1
}

/** Yozish davomida chiroyli ko'rinish: "+998 90 123 45 67". Boshidagi +998 o'chmaydi. */
export function formatPhoneInput(raw) {
  let d = String(raw ?? '').replace(/\D/g, '')
  if (!d) return ''
  if (d.length <= 3 && String(raw).trim().startsWith('+') && '998'.startsWith(d)) return '+998 ' // prefiksni o'chirib bo'lmaydi (bo'sh maydon blur'da tozalanadi)
  if (d.startsWith('998998')) d = d.slice(3) // "+998 " turgan maydonga to'liq raqam joylashtirildi
  if (!d.startsWith('998')) d = `998${d}`
  d = d.slice(0, 12)
  const rest = d.slice(3)
  const parts = [rest.slice(0, 2), rest.slice(2, 5), rest.slice(5, 7), rest.slice(7, 9)].filter(Boolean)
  return ['+998', ...parts].join(' ')
}

/** Telefon maydoni xatosi (bo'lmasa null). required=false da bo'sh qiymat xato emas. */
export function phoneError(raw, required = true) {
  const s = String(raw ?? '').trim()
  if (!s || s === '+998') return required ? t('Telefon kiritilmagan') : null
  return isValidPhone(s) ? null : t("Telefon raqam noto'g'ri. Namuna: +998 90 123 45 67")
}

const NAME = /^\p{L}[\p{L}'‘’ʻʼ`-]+( \p{L}[\p{L}'‘’ʻʼ`-]+)+$/u

/** Bemor ismi: kamida ism va familiya, faqat harflar. */
export function nameError(raw) {
  const s = String(raw ?? '').trim().replace(/\s+/g, ' ')
  if (!s) return t('Ism kiritilmagan')
  return NAME.test(s) && s.length <= 150 ? null : t("Ism va familiyani to'liq yozing (faqat harflar)")
}

export const cleanName = (raw) => String(raw ?? '').trim().replace(/\s+/g, ' ')
