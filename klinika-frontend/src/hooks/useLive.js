import { useEffect, useRef, useState } from 'react'
import { onStatus, subscribe } from '../live/live.js'

/**
 * Sahifani jonli o'zgarishlarga ulaydi: topics'dan birortasida o'zgarish bo'lsa, onChange chaqiriladi.
 * Bir zumda kelgan bir nechta xabar bitta qayta yuklashga birlashtiriladi (debounce).
 * filter(data): faqat kerakli xabarlar (masalan, shu suhbat). Qaytadi: ulanish holati.
 */
export function useLive(topics, onChange, { debounce = 400, filter } = {}) {
  const handler = useRef(onChange)
  const accept = useRef(filter)
  handler.current = onChange
  accept.current = filter
  const key = Array.isArray(topics) ? topics.join(',') : topics

  useEffect(() => {
    if (!key) return undefined
    let timer = null
    const fire = (data) => {
      if (accept.current && !data?.reconnected && !accept.current(data)) return
      clearTimeout(timer)
      timer = setTimeout(() => handler.current?.(data), debounce)
    }
    const offs = key.split(',').map((topic) => subscribe(topic, fire))
    return () => {
      clearTimeout(timer)
      offs.forEach((off) => off())
    }
  }, [key, debounce])

  return useLiveStatus()
}

export function useLiveStatus() {
  const [connected, setConnected] = useState(false)
  useEffect(() => onStatus(setConnected), [])
  return connected
}
