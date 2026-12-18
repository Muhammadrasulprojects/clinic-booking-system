import { useEffect, useRef, useState } from 'react'
import { queueApi } from '../api/endpoints.js'

/**
 * Navbatning jonli oqimiga ulanadi (Server-Sent Events). Navbat o'zgarganda onBoard(board) chaqiriladi.
 * Ulanish uzilsa, brauzer o'zi qayta ulanadi. Qaytadi: ulanish holati (true/false).
 */
export function useQueueStream(onBoard, { demo = false } = {}) {
  const handler = useRef(onBoard)
  handler.current = onBoard
  const [connected, setConnected] = useState(false)
  const first = useRef(true)

  useEffect(() => {
    // Demo akkaunt: jonli oqim token yubora olmaydi (haqiqiy navbatni ko'rsatardi), shuning uchun
    // demo navbat har 10 soniyada so'raladi
    if (demo) {
      let live = true
      const load = () => queueApi.board().then((b) => {
        if (!live) return
        setConnected(true)
        const initial = first.current
        first.current = false
        handler.current(b, { initial })
      }).catch(() => live && setConnected(false))
      load()
      const timer = setInterval(load, 10000)
      return () => {
        live = false
        clearInterval(timer)
      }
    }
    const deliver = (board) => {
      // Ulangan zahoti keladigan birinchi xabar o'zgarish emas, joriy holat
      const initial = first.current
      first.current = false
      handler.current(board, { initial })
    }
    const source = new EventSource('/api/queue/stream')
    source.onopen = () => setConnected(true)
    source.onerror = () => setConnected(false)
    source.addEventListener('queue', (event) => {
      try {
        deliver(JSON.parse(event.data))
      } catch {
        /* buzilgan xabarni o'tkazib yuboramiz */
      }
    })
    // 16.9: proksi (masalan, Cloudflare) oqimni ushlab qolsa ham televizordagi ekran eskirib qolmasin
    const timer = setInterval(() => queueApi.board().then(deliver).catch(() => {}), 30000)
    return () => {
      source.close()
      clearInterval(timer)
    }
  }, [demo])

  return connected
}
