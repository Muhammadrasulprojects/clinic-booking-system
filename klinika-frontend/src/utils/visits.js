import { authorizedFetch } from '../api/client.js'

/**
 * Sayt tashriflari (16.12): har bir sahifa ochilishi anonim sanaladi. Brauzerda tasodifiy identifikator
 * (localStorage), serverda uning xeshi saqlanadi — ism, email yoki IP emas. "Kuzatmang" sozlamasi hurmat qilinadi.
 * So'rov brauzer bo'sh paytida ketadi va javobi kutilmaydi: sahifa tezligiga ta'sir qilmaydi.
 */
const KEY = 'bm.vid'
const SESSION = 'bm.ref.sent'
let last = null

export function trackVisit(path) {
  try {
    if (navigator.doNotTrack === '1' || navigator.globalPrivacyControl === true) return
    if (path === last) return
    last = path
    let vid = localStorage.getItem(KEY)
    if (!vid) {
      vid = crypto.randomUUID?.() ?? `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 12)}`
      localStorage.setItem(KEY, vid)
    }
    // Qayerdan kelgani faqat birinchi sahifada (keyingi sahifalar sayt ichidagi o'tishlar)
    let ref = null
    if (!sessionStorage.getItem(SESSION)) {
      sessionStorage.setItem(SESSION, '1')
      if (document.referrer && !document.referrer.startsWith(window.location.origin)) ref = document.referrer
    }
    const body = JSON.stringify({ vid, path, ref })
    const send = () => authorizedFetch('/api/visits', {
      method: 'POST', body, keepalive: true, headers: { 'Content-Type': 'application/json' },
    }).catch(() => {})
    if (window.requestIdleCallback) window.requestIdleCallback(send, { timeout: 4000 })
    else setTimeout(send, 1200)
  } catch {
    /* maxfiy rejim yoki saqlash taqiqlangan: sanalmaydi */
  }
}
