// Jonli yangilanishlar: bitta umumiy ulanish (Server-Sent Events) butun ilova uchun.
// EventSource Authorization sarlavhasini yubora olmaydi, shuning uchun oqim fetch() bilan o'qiladi.
// Xabarda ma'lumotning o'zi yo'q, faqat "nima o'zgardi" (topic): sahifa kerakli ro'yxatni odatdagidek qayta oladi.
import { authorizedFetch, getToken, onTokenChange, refreshSession } from '../api/client.js'

const listeners = new Map() // topic -> Set<fn>
const statusListeners = new Set()
let controller = null
let connected = false
let everConnected = false
let retry = 0
let timer = null

function setStatus(value) {
  if (connected === value) return
  connected = value
  statusListeners.forEach((fn) => fn(value))
}

function wanted() {
  return listeners.size > 0 && Boolean(getToken())
}

function emit(topic, data) {
  listeners.get(topic)?.forEach((fn) => {
    try {
      fn(data)
    } catch {
      /* bitta sahifadagi xato boshqalarga ta'sir qilmasin */
    }
  })
}

function dispatch(block) {
  let event = 'message'
  let data = ''
  for (const line of block.split(/\r?\n/)) {
    if (!line || line.startsWith(':')) continue // ping
    if (line.startsWith('event:')) event = line.slice(6).trim()
    else if (line.startsWith('data:')) data += line.slice(5).trim()
  }
  let payload = {}
  try {
    payload = data ? JSON.parse(data) : {}
  } catch {
    return
  }
  if (event === 'ready') {
    // Uzilish paytida o'tkazib yuborilgan o'zgarishlar bo'lishi mumkin: hamma sahifa bir marta yangilansin
    if (everConnected) [...listeners.keys()].forEach((topic) => emit(topic, { reconnected: true }))
    everConnected = true
    return
  }
  emit(event, payload)
}

async function connect() {
  if (controller || !wanted()) return
  const mine = new AbortController()
  controller = mine
  try {
    const response = await authorizedFetch('/api/live/stream', {
      signal: mine.signal,
      headers: { Accept: 'text/event-stream' },
    })
    if (response.status === 401) {
      await refreshSession().catch(() => null)
      throw new Error('auth')
    }
    if (!response.ok || !response.body) throw new Error(`status ${response.status}`)
    setStatus(true)
    retry = 0
    const reader = response.body.getReader()
    const decoder = new TextDecoder()
    let buffer = ''
    for (;;) {
      const { value, done } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })
      let match
      while ((match = /\r?\n\r?\n/.exec(buffer))) {
        dispatch(buffer.slice(0, match.index))
        buffer = buffer.slice(match.index + match[0].length)
      }
    }
  } catch {
    /* uzildi yoki to'xtatildi: quyida qayta ulanamiz */
  } finally {
    if (controller === mine) controller = null
    setStatus(false)
    if (!mine.signal.aborted) schedule()
  }
}

function schedule() {
  clearTimeout(timer)
  if (!wanted()) return
  // 1, 2, 4 ... 30 soniya: server qayta ishga tushayotgan bo'lsa, so'rovlar bilan bosib qo'ymaymiz
  const delay = Math.min(30_000, 1000 * 2 ** retry) + Math.random() * 500
  retry = Math.min(retry + 1, 5)
  timer = setTimeout(connect, delay)
}

function stop() {
  clearTimeout(timer)
  controller?.abort()
  controller = null
  setStatus(false)
}

onTokenChange((value) => {
  if (!value) stop()
  else if (wanted() && !controller) connect()
})

if (typeof document !== 'undefined') {
  // Kompyuter uyqudan chiqqanda yoki tab qayta ochilganda darhol ulanamiz
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible' && wanted() && !controller) {
      retry = 0
      connect()
    }
  })
}

/** topic: 'appointments' | 'billing' | 'lab' | 'stock' | 'requests' | 'chat'. Qaytadi: obunani bekor qilish funksiyasi. */
export function subscribe(topic, fn) {
  if (!listeners.has(topic)) listeners.set(topic, new Set())
  listeners.get(topic).add(fn)
  if (!controller) connect()
  return () => {
    const set = listeners.get(topic)
    set?.delete(fn)
    if (set && set.size === 0) listeners.delete(topic)
    if (listeners.size === 0) stop()
  }
}

export function onStatus(fn) {
  statusListeners.add(fn)
  fn(connected)
  return () => statusListeners.delete(fn)
}
