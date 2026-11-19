import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { getToken, setToken, setUnauthorizedHandler } from '../api/client.js'
import { authApi, profileApi } from '../api/endpoints.js'
import { getLang } from '../i18n/index.js'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [ready, setReady] = useState(false)

  const logout = useCallback(() => {
    setToken(null)
    setUser(null)
  }, [])

  // Sahifa yangilanganda: token bo'lsa, foydalanuvchini serverdan qayta olamiz
  useEffect(() => {
    setUnauthorizedHandler(logout)
    if (!getToken()) {
      setReady(true)
      return
    }
    profileApi.me()
      .then(setUser)
      .catch(logout)
      .finally(() => setReady(true))
  }, [logout])

  const login = useCallback(async (email, password) => {
    const res = await authApi.login(email, password)
    setToken(res.token)
    setUser(res.user)
    return res.user
  }, [])

  const register = useCallback(async (data) => {
    const res = await authApi.register({ ...data, lang: getLang() })
    setToken(res.token)
    setUser(res.user)
    return res.user
  }, [])

  const value = useMemo(
    () => ({ user, ready, login, register, logout, setUser }),
    [user, ready, login, register, logout],
  )
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  return useContext(AuthContext)
}
