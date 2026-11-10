// Backend bilan ishlash uchun yagona joy: token qo'shish, xatolarni bir xil ko'rinishga keltirish.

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

export async function api(path, { method = 'GET', body, params } = {}) {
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
      body: body !== undefined ? JSON.stringify(body) : undefined,
    })
  } catch {
    throw new ApiError(0, "Server bilan bog'lanib bo'lmadi. Backend ishlab turganini tekshiring.")
  }

  if (response.status === 204) return null
  const data = await response.json().catch(() => null)

  if (!response.ok) {
    if (response.status === 401 && token && unauthorizedHandler) unauthorizedHandler()
    throw new ApiError(
      response.status,
      data?.message || `Xato yuz berdi (${response.status})`,
      data?.fieldErrors || null,
    )
  }
  return data
}
