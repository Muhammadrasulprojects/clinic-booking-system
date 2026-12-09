// Shrift saytning o'zidan beriladi (Google Fonts'ga so'rov yo'q): sahifa tezroq chiziladi, tashqi serverga bog'liq emas.
// Brauzer faqat kerakli harf to'plamini (lotin yoki kirill) yuklab oladi.
import '@fontsource/onest/400.css'
import '@fontsource/onest/500.css'
import '@fontsource/onest/600.css'
import '@fontsource/onest/700.css'
import '@fontsource/onest/800.css'
import './index.css'
import { loadDict } from './i18n/index.js'

// Til endigina almashtirilgan bo'lsa, sahifa yangi tilda yumshoq paydo bo'ladi (LangContext.setLang)
try {
  if (sessionStorage.getItem('klinika.lang.switched')) {
    sessionStorage.removeItem('klinika.lang.switched')
    document.documentElement.classList.add('lang-entering')
    setTimeout(() => document.documentElement.classList.remove('lang-entering'), 900)
  }
} catch { /* sessionStorage yo'q */ }

// Avval tanlangan til lug'ati, keyin ilova kodi yuklanadi: shunda hamma matnlar birinchi chizishdanoq to'g'ri tilda.
// (O'zbek tilida lug'at yo'q, ilova darhol yuklanadi.)
loadDict()
  .catch(() => {})
  .then(() => import('./bootstrap.jsx'))
  .then((m) => m.default())
