// Ikki tilli interfeys. Kalit sifatida o'zbekcha matnning o'zi ishlatiladi: t("Kirish").
// Rus tilida lug'atdan (ru.js) tarjimasi olinadi, topilmasa o'zbekchasi ko'rsatiladi.
// Shuning uchun tarjimasi hali yozilmagan matn ham hech qachon "bo'sh" yoki kalit ko'rinishida chiqmaydi.
import ru from './ru.js'

const KEY = 'klinika.lang'
export const LANGS = [
  { code: 'uz', label: "O'zbekcha", short: "O'z" },
  { code: 'ru', label: 'Русский', short: 'Ру' },
]

const stored = localStorage.getItem(KEY)
let lang = stored === 'ru' ? 'ru' : 'uz'
document.documentElement.lang = lang

export const getLang = () => lang

/** Foydalanuvchi tilni shu qurilmada o'zi tanlaganmi (yoki hali standart til turibdimi). */
export const hasChosenLang = () => stored !== null || localStorage.getItem(KEY) !== null

export function applyLang(value, remember = true) {
  lang = value === 'ru' ? 'ru' : 'uz'
  if (remember) localStorage.setItem(KEY, lang)
  document.documentElement.lang = lang
}

/** t("Salom, {name}", { name: "Ali" }) */
export function t(text, vars) {
  let out = lang === 'ru' ? (ru[text] ?? text) : text
  if (vars) {
    for (const [key, value] of Object.entries(vars)) out = out.replaceAll(`{${key}}`, value)
  }
  return out
}

/** Son bilan kelishish: plural(3, "ta tashrif", ["визит", "визита", "визитов"]) -> "3 ta tashrif" / "3 визита" */
export function plural(n, uz, ruForms) {
  if (lang !== 'ru') return `${n} ${uz}`
  const mod10 = n % 10
  const mod100 = n % 100
  const form = mod10 === 1 && mod100 !== 11 ? ruForms[0]
    : mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14) ? ruForms[1] : ruForms[2]
  return `${n} ${form}`
}
