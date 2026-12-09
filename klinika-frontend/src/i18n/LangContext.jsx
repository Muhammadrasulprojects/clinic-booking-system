import { createContext, Fragment, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { applyLang, getLang, hasChosenLang, loadDict } from './index.js'
import { profileApi } from '../api/endpoints.js'
import { useAuth } from '../auth/AuthContext.jsx'

const LangContext = createContext(null)

/**
 * Til almashganda butun sahifa qayta chiziladi (key o'zgaradi), shuning uchun komponentlar
 * oddiy t() funksiyasidan foydalanaveradi. Kirgan foydalanuvchi uchun til serverga ham saqlanadi:
 * email va Telegram xabarlari shu tilda keladi.
 */
export function LangProvider({ children }) {
  const { user } = useAuth()
  const [lang] = useState(getLang())

  // Til almashganda sahifa qayta yuklanadi: hamma matnlar (modul o'zgarmaslari ham) yangi tilda chiqadi.
  // Sakrash bo'lmasligi uchun: kontent avval yumshoq so'nadi, yangi tilda esa yumshoq paydo bo'ladi (main.jsx).
  const setLang = useCallback(async (value) => {
    if (value === getLang()) return
    applyLang(value)
    const root = document.documentElement
    const calm = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
    if (!calm) {
      root.classList.add('lang-leaving')
      try {
        sessionStorage.setItem('klinika.lang.switched', '1')
      } catch { /* xususiy rejim: shunchaki animatsiyasiz */ }
    }
    await Promise.all([
      user ? profileApi.setLang(value).catch(() => {}) : null,
      loadDict(value).catch(() => {}), // lug'at keshga tushadi: yangi sahifa tezroq chiziladi
      new Promise((r) => setTimeout(r, calm ? 0 : 260)),
    ])
    window.location.reload()
  }, [user])

  // Tizimga kirganda: shu qurilmada til tanlangan bo'lsa, uni serverga yozamiz;
  // tanlanmagan bo'lsa, foydalanuvchining saqlangan tilini olamiz.
  useEffect(() => {
    if (!user || !user.lang || user.lang === getLang()) return
    if (hasChosenLang()) {
      profileApi.setLang(getLang()).catch(() => {})
    } else {
      applyLang(user.lang)
      window.location.reload()
    }
  }, [user])

  const value = useMemo(() => ({ lang, setLang }), [lang, setLang])
  return (
    <LangContext.Provider value={value}>
      <Fragment key={lang}>{children}</Fragment>
    </LangContext.Provider>
  )
}

export function useLang() {
  return useContext(LangContext)
}
