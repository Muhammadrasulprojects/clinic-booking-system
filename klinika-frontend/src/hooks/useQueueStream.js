import { useEffect, useRef, useState } from 'react'

/**
 * Navbatning jonli oqimiga ulanadi (Server-Sent Events). Navbat o'zgarganda onBoard(board) chaqiriladi.
 * Ulanish uzilsa, brauzer o'zi qayta ulanadi. Qaytadi: ulanish holati (true/false).
 */
export function useQueueStream(onBoard) {
  const handler = useRef(onBoard)
  handler.current = onBoard
  const [connected, setConnected] = useState(false)
  const first = useRef(true)

  useEffect(() => {
    const source = new EventSource('/api/queue/stream')
    source.onopen = () => setConnected(true)
    source.onerror = () => setConnected(false)
    source.addEventListener('queue', (event) => {
      // Ulangan zahoti keladigan birinchi xabar o'zgarish emas, joriy holat
      const initial = first.current
      first.current = false
      try {
        handler.current(JSON.parse(event.data), { initial })
      } catch {
        /* buzilgan xabarni o'tkazib yuboramiz */
      }
    })
    return () => source.close()
  }, [])

  return connected
}
