// Uch tilli interfeys: o'zbek (asosiy), rus, ingliz. Kalit sifatida o'zbekcha matnning o'zi ishlatiladi: t("Kirish").
// Rus/ingliz tilida lug'atdan (ru.js, en.js) tarjimasi olinadi, topilmasa o'zbekchasi ko'rsatiladi.
// Shuning uchun tarjimasi hali yozilmagan matn ham hech qachon "bo'sh" yoki kalit ko'rinishida chiqmaydi.
//
// Lug'at ilova kodidan OLDIN yuklanadi (main.jsx), til almashganda sahifa qayta yuklanadi: shuning uchun
// modul darajasidagi o'zgarmaslar (holat nomlari va h.k.) ham doim to'g'ri tilda bo'ladi.

const KEY = 'klinika.lang'
export const LANGS = [
  { code: 'uz', label: "O'zbekcha", short: "O'z" },
  { code: 'ru', label: 'Русский', short: 'Ру' },
  { code: 'en', label: 'English', short: 'En' },
]
const CODES = LANGS.map((l) => l.code)
const normalize = (v) => (CODES.includes(v) ? v : 'uz')

let stored = null
try {
  stored = localStorage.getItem(KEY)
} catch { /* xususiy rejim */ }
let lang = normalize(stored)
document.documentElement.lang = lang

let dict = {}
const loaders = {
  ru: () => import('./ru.js'),
  en: () => import('./en.js'),
}

/** Tanlangan til lug'atini yuklaydi (alohida fayl: o'zbek tilida hech narsa yuklanmaydi). */
export function loadDict(value = lang) {
  const loader = loaders[value]
  if (!loader) return Promise.resolve()
  return loader().then((m) => {
    if (value === lang) dict = m.default
  })
}

export const getLang = () => lang

/** Foydalanuvchi tilni shu qurilmada o'zi tanlaganmi (yoki hali standart til turibdimi). */
export function hasChosenLang() {
  try {
    return localStorage.getItem(KEY) !== null
  } catch {
    return false
  }
}

/** Tilni saqlaydi. Yangi til butun sahifani qayta yuklash bilan qo'llanadi (setLang, LangContext). */
export function applyLang(value, remember = true) {
  lang = normalize(value)
  if (remember) {
    try {
      localStorage.setItem(KEY, lang)
    } catch { /* xususiy rejim */ }
  }
  document.documentElement.lang = lang
}

/** t("Salom, {name}", { name: "Ali" }) */
export function t(text, vars) {
  let out = lang === 'uz' ? text : (dict[text] ?? text)
  if (vars) {
    // false/null/undefined bo'sh joy bo'ladi: { 1: shart && ', qabulda' } matnga "false" qo'shib yubormaydi
    for (const [key, value] of Object.entries(vars)) out = out.replaceAll(`{${key}}`, value === false || value == null ? '' : value)
  }
  return out
}

/**
 * Ma'lumot nomlari (xizmat, mutaxassislik, shifokor haqida matn, tizim yozgan izohlar) uchun: lug'atda shu
 * matnning tarjimasi bo'lsa (masalan, demo xizmatlar), tarjimasi; bo'lmasa o'zi. Bo'sh qiymat o'zgarmaydi.
 */
export function td(text) {
  return text == null || text === '' ? text : t(text)
}

/**
 * Son bilan kelishish: plural(3, "ta tashrif", ["визит", "визита", "визитов"], ["visit", "visits"])
 * -> "3 ta tashrif" / "3 визита" / "3 visits"
 */
export function plural(n, uz, ruForms, enForms) {
  if (lang === 'en' && enForms) return `${n} ${n === 1 ? enForms[0] : enForms[1]}`
  if (lang !== 'ru') return `${n} ${uz}`
  const mod10 = n % 10
  const mod100 = n % 100
  const form = mod10 === 1 && mod100 !== 11 ? ruForms[0]
    : mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14) ? ruForms[1] : ruForms[2]
  return `${n} ${form}`
}

/** Sana/son formatlash uchun Intl locale. */
export const locale = () => ({ uz: 'uz-Latn-UZ', ru: 'ru-RU', en: 'en-GB' }[lang])
