import { api } from '../api/client.js'
import { EXPECTED_VERSION } from '../components/BackendStatus.jsx'

// Foydalanuvchiga ta'sir qilmaydigan yoki bizga bog'liq bo'lmagan shovqin
const IGNORE = [
  /ResizeObserver loop/i,
  /^Script error\.?$/i,          // boshqa domendagi skript (brauzer kengaytmasi)
  /AbortError|The user aborted/i,
  /Load failed|NetworkError|Failed to fetch$/i, // internet uzildi: xato emas
]
const MAX_PER_PAGE = 20
const sent = new Set()

/**
 * Brauzerdagi kutilmagan xatoni serverga yuboradi: admin uni "Tizim → Xatolar" bo'limida ko'radi (16.6).
 * Bir xil xato bir sahifada bir marta, jami 20 tadan ko'p emas. Yuborib bo'lmasa, jim o'tadi.
 */
export function reportError(error, where) {
  try {
    const message = String(error?.message ?? error ?? '').slice(0, 2000)
    if (!message || IGNORE.some((r) => r.test(message))) return
    const stack = String(error?.stack ?? where ?? '').slice(0, 20000)
    const key = message + stack.split('\n')[1]
    if (sent.has(key) || sent.size >= MAX_PER_PAGE) return
    sent.add(key)
    api('/api/errors', {
      method: 'POST',
      body: { message, stack, path: window.location.pathname, version: EXPECTED_VERSION },
    }).catch(() => {})
  } catch {
    /* xato haqida xabar berishning o'zi xato bermasin */
  }
}

/**
 * Global ushlagichlar. Yangi versiya o'rnatilgandan keyin eski sahifa yo'q bo'lgan faylni so'rasa
 * ("dynamically imported module"), sahifa bir marta o'zi yangilanadi: bu xato emas, eskirgan kesh.
 */
export function installErrorReporting() {
  window.addEventListener('error', (e) => reportError(e.error ?? e.message, `${e.filename}:${e.lineno}`))
  window.addEventListener('unhandledrejection', (e) => {
    const reason = e.reason
    if (reason && typeof reason.status === 'number') return // API xatosi: server o'zi biladi
    if (/dynamically imported module|Importing a module script failed/i.test(String(reason?.message))) {
      reloadOnce()
      return
    }
    reportError(reason)
  })
}

export function reloadOnce() {
  try {
    if (sessionStorage.getItem('klinika.reloaded')) return
    sessionStorage.setItem('klinika.reloaded', '1')
  } catch {
    return
  }
  window.location.reload()
}
