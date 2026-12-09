// Backend bilan ishlash uchun yagona joy: token qo'shish, muddati tugagan tokenni yangilash,
// xatolarni bir xil ko'rinishga keltirish.
//
// Kirish ikki tokenda:
// - access token (15 daqiqa) faqat xotirada turadi, localStorage'da emas: XSS bo'lsa ham saqlanib qolmaydi;
// - refresh token HttpOnly cookie'da (JavaScript ko'rmaydi). Access token tugasa, /api/auth/refresh yangisini beradi.

import { getLang, t } from '../i18n/index.js'

// Eski versiyalar tokenni localStorage'da saqlardi: endi kerak emas, tozalab qo'yamiz
try { localStorage.removeItem('klinika.token') } catch { /* private rejim */ }

let token = null
let unauthorizedHandler = null
let refreshing = null
const tokenListeners = new Set()

export function getToken() {
  return token
}

export function setToken(value) {
  token = value
  tokenListeners.forEach((fn) => fn(value))
}

/** Token o'zgarganda (kirish, yangilanish, chiqish) chaqiriladi. Masalan, jonli ulanish yangi token bilan qayta ulanadi. */
export function onTokenChange(fn) {
  tokenListeners.add(fn)
  return () => tokenListeners.delete(fn)
}

/** Seans tugaganda (yangilab bo'lmadi) AuthContext foydalanuvchini tizimdan chiqaradi. */
export function setUnauthorizedHandler(fn) {
  unauthorizedHandler = fn
}

/** Backend qaytargan ApiError: { status, message, fieldErrors, code }. code: masalan "EMAIL_NOT_VERIFIED". */
export class ApiError extends Error {
  constructor(status, message, fieldErrors = null, code = null) {
    super(message)
    this.status = status
    this.fieldErrors = fieldErrors
    this.code = code
  }
}

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

/**
 * Cookie'dagi refresh token bilan yangi access token oladi. Bir vaqtda bir nechta so'rov 401 olsa ham,
 * yangilash bitta bo'ladi (qolganlari shu natijani kutadi). Natija: { token, user } yoki null (seans yo'q).
 */
export function refreshSession() {
  if (!refreshing) {
    refreshing = (async () => {
      for (let attempt = 0; attempt < 3; attempt++) {
        let response
        try {
          response = await fetch('/api/auth/refresh', {
            method: 'POST',
            credentials: 'same-origin',
            headers: { 'Accept-Language': getLang() },
          })
        } catch {
          throw new ApiError(0, t("Server bilan bog'lanib bo'lmadi. Backend ishlab turganini tekshiring."))
        }
        // 409: boshqa tab ayni paytda yangiladi, bir zumdan keyin yangi cookie bilan qayta urinamiz
        if (response.status === 409) {
          await sleep(300 + attempt * 300)
          continue
        }
        if (!response.ok) {
          setToken(null)
          return null
        }
        const data = await response.json()
        setToken(data.token)
        return data
      }
      setToken(null)
      return null
    })().finally(() => {
      refreshing = null
    })
  }
  return refreshing
}

async function send(url, { method, body, form, headersExtra }) {
  const headers = { 'Accept-Language': getLang(), ...headersExtra }
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  if (token) headers.Authorization = `Bearer ${token}`
  try {
    return await fetch(url, {
      method,
      headers,
      credentials: 'same-origin',
      body: form ?? (body !== undefined ? JSON.stringify(body) : undefined),
    })
  } catch {
    throw new ApiError(0, t("Server bilan bog'lanib bo'lmadi. Backend ishlab turganini tekshiring."))
  }
}

/**
 * So'rov yuboradi; access token muddati tugagan bo'lsa (401), bir marta yangilab, qayta yuboradi.
 * /api/auth/* manzillari yangilanmaydi (kirish, refresh o'zi).
 */
async function request(path, options) {
  let response = await send(path, options)
  if (response.status === 401 && token && !path.startsWith('/api/auth/login') && !path.startsWith('/api/auth/refresh')) {
    const fresh = await refreshSession().catch(() => null)
    if (fresh) {
      response = await send(path, options)
    } else if (unauthorizedHandler) {
      unauthorizedHandler()
    }
  }
  return response
}

async function toError(response, fallback) {
  const data = await response.json().catch(() => null)
  // Backend xabarlari so'rov tilida keladi; eski xabarlar o'zbekcha bo'lsa, lug'at bo'yicha tarjima qilinadi
  const fieldErrors = data?.fieldErrors
    ? Object.fromEntries(Object.entries(data.fieldErrors).map(([k, v]) => [k, t(v)]))
    : null
  return new ApiError(response.status, data?.message ? t(data.message) : `${fallback} (${response.status})`, fieldErrors,
    data?.error ?? null)
}

/** form: FormData (fayl yuklash). Bunda Content-Type sarlavhasini brauzer o'zi qo'yadi. */
export async function api(path, { method = 'GET', body, params, form } = {}) {
  const url = new URL(path, window.location.origin)
  if (params) {
    Object.entries(params).forEach(([key, value]) => {
      if (value !== undefined && value !== null && value !== '') url.searchParams.set(key, value)
    })
  }
  const response = await request(url.pathname + url.search, { method, body, form })
  if (response.status === 204) return null
  if (!response.ok) throw await toError(response, t('Xato yuz berdi'))
  return response.json().catch(() => null)
}

/** Faylni (masalan, PDF) token bilan yuklab oladi va brauzerga "saqlash" uchun beradi. */
export async function downloadFile(path, filename) {
  const response = await request(path, { method: 'GET' })
  if (!response.ok) throw await toError(response, t("Faylni yuklab bo'lmadi"))
  const url = URL.createObjectURL(await response.blob())
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  link.remove()
  setTimeout(() => URL.revokeObjectURL(url), 10_000)
}

/** Jonli oqim uchun: token bilan fetch (EventSource sarlavha yubora olmaydi). */
export function authorizedFetch(path, init = {}) {
  const headers = { 'Accept-Language': getLang(), ...(init.headers ?? {}) }
  if (token) headers.Authorization = `Bearer ${token}`
  return fetch(path, { ...init, headers, credentials: 'same-origin' })
}
