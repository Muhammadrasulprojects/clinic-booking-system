import { useCallback, useEffect, useRef, useState } from 'react'
import { onTokenChange } from '../api/client.js'

/**
 * Ma'lumot yuklash uchun kichik yordamchi.
 *   const { data, error, loading, refreshing, reload } = useLoad(() => doctorApi.get(id), [id])
 *
 * Uchinchi argument (kesh kaliti) berilsa, sahifa avvalgi ochilishdagi ma'lumotni darhol ko'rsatadi
 * va orqada yangilaydi (stale-while-revalidate):
 *   useLoad(() => adminApi.doctors({ q, page }), [q, page], 'admin:doctors')
 * Kalit + deps bitta so'rovni aniqlaydi, shuning uchun loader ishlatgan hamma o'zgaruvchilar deps ichida bo'lsin.
 * Kesh faqat xotirada (sahifa yangilansa tozalanadi), foydalanuvchi chiqsa yoki boshqasi kirsa ham tozalanadi.
 */
export function useLoad(loader, deps, cacheKey) {
  const key = cacheKey ? `${cacheKey}|${JSON.stringify(deps)}` : null
  const [state, setState] = useState(() => {
    const hit = key && readCache(key)
    return hit ? { data: hit, error: null, loading: false } : { data: null, error: null, loading: true }
  })
  const [version, setVersion] = useState(0)
  const prevKey = useRef(undefined)

  // eslint-disable-next-line react-hooks/exhaustive-deps
  const run = useCallback(loader, deps)

  useEffect(() => {
    let cancelled = false
    const hit = key && readCache(key)
    if (prevKey.current === undefined) {
      // Birinchi ochilish: boshlang'ich holat allaqachon keshdan olingan (bo'lsa)
      setState((s) => ({ ...s, refreshing: true }))
    } else if (hit && key !== prevKey.current) {
      // Filtr yoki sahifa o'zgardi va bu natija avval ko'rilgan: darhol ko'rsatiladi
      setState({ data: hit, error: null, loading: false, refreshing: true })
    } else {
      // reload() yoki yangi so'rov: avvalgidek
      setState((s) => ({ ...s, loading: true, refreshing: true, error: null }))
    }
    prevKey.current = key
    const epoch = cacheEpoch
    run()
      .then((data) => {
        if (key && epoch === cacheEpoch) writeCache(key, data)
        if (!cancelled) setState({ data, error: null, loading: false, refreshing: false })
      })
      .catch((error) => {
        if (key) cache.delete(key)
        if (!cancelled) setState({ data: null, error, loading: false, refreshing: false })
      })
    return () => {
      cancelled = true
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [run, version])

  const reload = useCallback(() => setVersion((v) => v + 1), [])
  return { ...state, refreshing: Boolean(state.refreshing), reload }
}

const MAX_ENTRIES = 120
const MAX_AGE_MS = 10 * 60 * 1000
const cache = new Map() // key -> { data, at }
let cacheEpoch = 0

function readCache(key) {
  const entry = cache.get(key)
  if (!entry) return null
  if (Date.now() - entry.at > MAX_AGE_MS) {
    cache.delete(key)
    return null
  }
  return entry.data
}

function writeCache(key, data) {
  cache.delete(key) // eng oxirgi ishlatilgan oxirga o'tadi
  cache.set(key, { data, at: Date.now() })
  while (cache.size > MAX_ENTRIES) cache.delete(cache.keys().next().value)
}

/** Keshni butunlay tozalash (chiqish, boshqa foydalanuvchi kirishi). */
export function clearLoadCache() {
  cache.clear()
  cacheEpoch++
}

// Token yangilanishi (refresh) bir foydalanuvchida keshni saqlaydi; chiqish yoki boshqa foydalanuvchi tozalaydi
let currentSubject = null
onTokenChange((token) => {
  const subject = token ? tokenSubject(token) : null
  if (subject !== currentSubject) {
    if (currentSubject !== null || !token) clearLoadCache()
    currentSubject = subject
  }
})

function tokenSubject(token) {
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
    return JSON.parse(atob(payload)).sub ?? token
  } catch {
    return token
  }
}
