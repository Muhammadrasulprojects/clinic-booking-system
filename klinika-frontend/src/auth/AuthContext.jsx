import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { refreshSession, setToken, setUnauthorizedHandler } from '../api/client.js'
import { authApi } from '../api/endpoints.js'
import { getLang } from '../i18n/index.js'

const AuthContext = createContext(null)

/**
 * Kirgan foydalanuvchi. Sahifa ochilganda refresh cookie orqali seans tiklanadi (token localStorage'da saqlanmaydi).
 * Ikki bosqichli kirish yoqilgan bo'lsa, login() { twoFactor: true, challenge } qaytaradi va
 * kirish verifyTwoFactor(challenge, code) bilan yakunlanadi.
 */
export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [ready, setReady] = useState(false)

  const clear = useCallback(() => {
    setToken(null)
    setUser(null)
  }, [])

  // Seans tugadi (yangilab bo'lmadi): ekrandagi foydalanuvchi ham chiqariladi
  useEffect(() => {
    setUnauthorizedHandler(clear)
    refreshSession()
      .then((res) => setUser(res?.user ?? null))
      .catch(() => setUser(null))
      .finally(() => setReady(true))
  }, [clear])

  const accept = useCallback((res) => {
    setToken(res.token)
    setUser(res.user)
    return res.user
  }, [])

  /** remember: "Meni eslab qol". Natija: foydalanuvchi yoki { twoFactor: true, challenge }. */
  const login = useCallback(async (email, password, remember = true) => {
    const res = await authApi.login(email, password, remember)
    if (res.twoFactorRequired) return { twoFactor: true, challenge: res.challenge }
    return accept(res)
  }, [accept])

  /** "Demo sifatida kirish": parolsiz, faqat namunaviy akkauntlarga. */
  const demoLogin = useCallback(async (role) => accept(await authApi.demoLogin(role)), [accept])

  const verifyTwoFactor = useCallback(async (challenge, code) => accept(await authApi.twoFactor(challenge, code)), [accept])

  /** Natija: foydalanuvchi yoki { verifyEmail } — emailga kelgan kodni kiritish kerak (16.6). */
  const register = useCallback(async (data) => {
    const res = await authApi.register({ ...data, lang: getLang() })
    if (res.verifyEmail) return { verifyEmail: res.verifyEmail }
    return accept(res)
  }, [accept])

  const verifyEmail = useCallback(async (email, code) => accept(await authApi.verifyEmail(email, code)), [accept])

  const logout = useCallback(async () => {
    try {
      await authApi.logout()
    } catch {
      /* server javob bermasa ham brauzerdan chiqamiz */
    }
    clear()
  }, [clear])

  /** Parol almashganda yoki boshqa holatlarda server yangi token va foydalanuvchini qaytaradi. */
  const value = useMemo(
    () => ({ user, ready, login, demoLogin, verifyTwoFactor, register, verifyEmail, logout, setUser, accept, clear }),
    [user, ready, login, demoLogin, verifyTwoFactor, register, verifyEmail, logout, accept, clear],
  )
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  return useContext(AuthContext)
}

/** Ruxsat bormi: admin uchun hammasi; xodim uchun admin belgilagan ruxsatlar (backend ham tekshiradi). */
export function can(user, permission) {
  if (!user) return false
  if (user.role === 'ADMIN') return true
  return Array.isArray(user.permissions) && user.permissions.includes(permission)
}
