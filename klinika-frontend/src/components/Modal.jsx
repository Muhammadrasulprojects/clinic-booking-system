import { t } from '../i18n/index.js'
import { useCallback, useEffect, useId, useRef, useState } from 'react'

// Ochiq oynalar: ustma-ust ochilganda Esc faqat eng ustidagisini yopadi
const stack = []

export default function Modal({ title, onClose, children, footer, wide = false }) {
  const dialogRef = useRef(null)
  const titleId = useId()
  const idRef = useRef(null)
  if (idRef.current === null) idRef.current = Symbol('modal')

  useEffect(() => {
    const id = idRef.current
    stack.push(id)
    return () => { stack.splice(stack.indexOf(id), 1) }
  }, [])

  // onClose har renderda yangi funksiya bo'lishi mumkin (masalan, () => setOpen(false)). Uni ref'da saqlaymiz:
  // aks holda effekt har bir harf yozilganda qayta ishlab, fokusni maydondan oynaga tortib olardi
  // (shifokor qabul oynasida faqat bitta harf yoza olardi).
  const onCloseRef = useRef(onClose)
  useEffect(() => {
    onCloseRef.current = onClose
  }, [onClose])

  // 16.12: yopilish ham yumshoq (oyna pastga cho'kib, fon so'nib) — 170 ms, keyin haqiqiy yopish
  const [closing, setClosing] = useState(false)
  const timer = useRef(null)
  const requestClose = useCallback(() => {
    if (timer.current) return
    const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
    if (reduce) {
      onCloseRef.current?.()
      return
    }
    setClosing(true)
    timer.current = setTimeout(() => onCloseRef.current?.(), 170)
  }, [])
  useEffect(() => () => clearTimeout(timer.current), [])

  useEffect(() => {
    const onKey = (e) => e.key === 'Escape' && stack[stack.length - 1] === idRef.current && requestClose()
    document.addEventListener('keydown', onKey)
    // Fokus faqat oyna ochilganda bir marta, va ichida fokuslangan maydon bo'lmasa
    if (!dialogRef.current?.contains(document.activeElement)) dialogRef.current?.focus()
    const previous = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      document.removeEventListener('keydown', onKey)
      document.body.style.overflow = previous
    }
  }, [requestClose])

  return (
    <div className={`modal-backdrop${closing ? ' is-closing' : ''}`} onMouseDown={(e) => e.target === e.currentTarget && requestClose()}>
      <div className={`modal${wide ? ' modal-wide' : ''}`} role="dialog" aria-modal="true" aria-labelledby={titleId} tabIndex={-1} ref={dialogRef}>
        <div className="modal-head">
          <h2 id={titleId}>{title}</h2>
          <button type="button" className="icon-btn" onClick={requestClose} aria-label={t('Yopish')}>
            ×
          </button>
        </div>
        <div className="modal-body">{children}</div>
        {footer && <div className="modal-foot">{footer}</div>}
      </div>
    </div>
  )
}
