import { useEffect } from 'react'

/**
 * Sahifa aylantirilganda [data-reveal] elementlari ko'rinish maydoniga kirishi bilan yumshoq paydo bo'ladi
 * ("is-visible" klassi). deps o'zgarsa (masalan, ma'lumot yuklandi), yangi elementlar ham kuzatiladi.
 */
export function useReveal(deps = []) {
  useEffect(() => {
    const els = document.querySelectorAll('[data-reveal]:not(.is-visible)')
    if (!('IntersectionObserver' in window)) {
      els.forEach((el) => el.classList.add('is-visible'))
      return undefined
    }
    const io = new IntersectionObserver((entries) => {
      for (const e of entries) {
        if (e.isIntersecting) {
          e.target.classList.add('is-visible')
          io.unobserve(e.target)
        }
      }
    }, { rootMargin: '0px 0px -8% 0px', threshold: 0.12 })
    els.forEach((el) => io.observe(el))
    return () => io.disconnect()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps)
}
