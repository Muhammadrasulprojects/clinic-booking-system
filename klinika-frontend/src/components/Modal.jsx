import { t } from '../i18n/index.js'
import { useEffect, useId, useRef } from 'react'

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

  useEffect(() => {
    const onKey = (e) => e.key === 'Escape' && stack[stack.length - 1] === idRef.current && onClose()
    document.addEventListener('keydown', onKey)
    dialogRef.current?.focus()
    const previous = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      document.removeEventListener('keydown', onKey)
      document.body.style.overflow = previous
    }
  }, [onClose])

  return (
    <div className="modal-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div className={`modal${wide ? ' modal-wide' : ''}`} role="dialog" aria-modal="true" aria-labelledby={titleId} tabIndex={-1} ref={dialogRef}>
        <div className="modal-head">
          <h2 id={titleId}>{title}</h2>
          <button type="button" className="icon-btn" onClick={onClose} aria-label={t('Yopish')}>
            ×
          </button>
        </div>
        <div className="modal-body">{children}</div>
        {footer && <div className="modal-foot">{footer}</div>}
      </div>
    </div>
  )
}
