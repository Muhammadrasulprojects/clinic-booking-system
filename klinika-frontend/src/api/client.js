// Backend bilan ishlash uchun yagona joy: token qo'shish, xatolarni bir xil ko'rinishga keltirish.

import { t } from '../i18n/index.js'

const TOKEN_KEY = 'klinika.token'

let token = localStorage.getItem(TOKEN_KEY)
let unauthorizedHandler = null

export function getToken() {
  return token
}

export function setToken(value) {
  token = value
  if (value) localStorage.setItem(TOKEN_KEY, value)
  else localStorage.removeItem(TOKEN_KEY)
}

/** Token muddati tugaganda (401) AuthContext foydalanuvchini tizimdan chiqaradi. */
export function setUnauthorizedHandler(fn) {
  unauthorizedHandler = fn
}

/** Backend qaytargan ApiError: { status, message, fieldErrors }. */
export class ApiError extends Error {
  constructor(status, message, fieldErrors = null) {
    super(message)
    this.status = status
    this.fieldErrors = fieldErrors
  }
}

/** form: FormData (fayl yuklash). Bunda Content-Type sarlavhasini brauzer o'zi qo'yadi. */
export async function api(path, { method = 'GET', body, params, form } = {}) {
  const url = new URL(path, window.location.origin)
  if (params) {
    Object.entries(params).forEach(([key, value]) => {
      if (value !== undefined && value !== null && value !== '') url.searchParams.set(key, value)
    })
  }

  const headers = {}
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  if (token) headers.Authorization = `Bearer ${token}`

  let response
  try {
    response = await fetch(url, {
      method,
      headers,
      body: form ?? (body !== undefined ? JSON.stringify(body) : undefined),
    })
  } catch {
    throw new ApiError(0, t("Server bilan bog'lanib bo'lmadi. Backend ishlab turganini tekshiring."))
  }

  if (response.status === 204) return null
  const data = await response.json().catch(() => null)

  if (!response.ok) {
    if (response.status === 401 && token && unauthorizedHandler) unauthorizedHandler()
    // Backend xabarlari o'zbek tilida. Lug'atda bori tarjima qilinadi, qolgani o'zbekcha ko'rsatiladi.
    const fieldErrors = data?.fieldErrors
      ? Object.fromEntries(Object.entries(data.fieldErrors).map(([k, v]) => [k, t(v)]))
      : null
    throw new ApiError(
      response.status,
      data?.message ? t(data.message) : `${t('Xato yuz berdi')} (${response.status})`,
      fieldErrors,
    )
  }
  return data
}

/** Faylni (masalan, PDF) token bilan yuklab oladi va brauzerga "saqlash" uchun beradi. */
export async function downloadFile(path, filename) {
  const headers = token ? { Authorization: `Bearer ${token}` } : {}
  let response
  try {
    response = await fetch(path, { headers })
  } catch {
    throw new ApiError(0, t("Server bilan bog'lanib bo'lmadi. Backend ishlab turganini tekshiring."))
  }
  if (!response.ok) {
    const data = await response.json().catch(() => null)
    if (response.status === 401 && token && unauthorizedHandler) unauthorizedHandler()
    throw new ApiError(response.status, data?.message ? t(data.message) : `${t("Faylni yuklab bo'lmadi")} (${response.status})`)
  }
  const url = URL.createObjectURL(await response.blob())
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  link.remove()
  setTimeout(() => URL.revokeObjectURL(url), 10_000)
}
