import { createContext, Fragment, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { applyLang, getLang, hasChosenLang } from './index.js'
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

  // Til almashganda sahifa qayta yuklanadi: hamma matnlar (modul o'zgarmaslari ham) yangi tilda chiqadi
  const setLang = useCallback(async (value) => {
    if (value === getLang()) return
    applyLang(value)
    if (user) await profileApi.setLang(value).catch(() => {})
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
