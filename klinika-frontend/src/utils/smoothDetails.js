/**
 * 16.12: "›" bosilganda ochiladigan bloklar (<details>) yumshoq ochiladi va yopiladi.
 * Yangi brauzerlarda (Chrome/Edge 131+) buni CSS o'zi qiladi (interpolate-size, ::details-content);
 * qolganlarida (Safari, Firefox) shu kichik skript balandlikni Web Animations bilan silliq o'zgartiradi.
 * Ochiladigan menyular (.nav-more, .more-menu, .cal-menu) va harakatni kamaytirish sozlamasi — tegilmaydi.
 */
const SKIP = '.nav-more, .more-menu, .cal-menu'
const DURATION = 260

export function installSmoothDetails() {
  if (typeof document === 'undefined' || typeof Element.prototype.animate !== 'function') return
  if (window.CSS?.supports?.('interpolate-size', 'allow-keywords')) return
  const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)')

  document.addEventListener('click', (e) => {
    if (e.defaultPrevented || reduce?.matches) return
    const summary = e.target.closest?.('summary')
    if (!summary) return
    // Sarlavha ichidagi havola yoki tugma o'z ishini qilsin
    const control = e.target.closest('a, button, input, select, textarea, label')
    if (control && control !== summary && summary.contains(control)) return
    const details = summary.parentElement
    if (!details || details.tagName !== 'DETAILS' || details.matches(SKIP)) return
    e.preventDefault()
    toggle(details, summary)
  })
}

function toggle(details, summary) {
  details._smooth?.cancel()
  const style = getComputedStyle(details)
  const start = `${details.offsetHeight}px`
  let end
  const opening = !details.open
  if (opening) {
    details.open = true
    end = `${details.offsetHeight}px`
  } else {
    end = `${summary.offsetHeight + parseFloat(style.paddingTop) + parseFloat(style.paddingBottom)
      + parseFloat(style.borderTopWidth) + parseFloat(style.borderBottomWidth)}px`
  }
  details.style.overflow = 'hidden'
  const anim = details.animate({ height: [start, end] }, { duration: DURATION, easing: 'cubic-bezier(0.2, 0.7, 0.2, 1)' })
  details._smooth = anim
  anim.onfinish = () => {
    details._smooth = null
    details.style.overflow = ''
    if (!opening) details.open = false
  }
  anim.oncancel = () => {
    details._smooth = null
    details.style.overflow = ''
  }
}
