import { useEffect, useState } from 'react'

/**
 * Admin hisobot va jurnal sahifalaridagi "Haqiqiy / Demo" tanlovi. Tanlov sahifalar orasida saqlanadi
 * (shu brauzer oynasi davomida). Demo tanlansa, API so'rovlariga demo=true qo'shiladi va server
 * faqat demo akkauntlar ma'lumotini qaytaradi.
 */
const KEY = 'klinika.reportWorld'
let demo = false
try {
  demo = sessionStorage.getItem(KEY) === 'demo'
} catch {
  demo = false
}
const listeners = new Set()

export function isReportDemo() {
  return demo
}

export function setReportDemo(value) {
  demo = Boolean(value)
  try {
    sessionStorage.setItem(KEY, demo ? 'demo' : 'real')
  } catch { /* xususiy rejim: tanlov faqat xotirada */ }
  listeners.forEach((fn) => fn(demo))
}

/** So'rov parametrlari uchun: { demo: true } yoki bo'sh. */
export function worldParams() {
  return demo ? { demo: true } : {}
}

/** Yuklab olish havolalari uchun: "&demo=true" yoki bo'sh qator. */
export function worldQuery(prefix = '&') {
  return demo ? `${prefix}demo=true` : ''
}

export function useReportDemo() {
  const [value, setValue] = useState(demo)
  useEffect(() => {
    listeners.add(setValue)
    return () => listeners.delete(setValue)
  }, [])
  return [value, setReportDemo]
}
