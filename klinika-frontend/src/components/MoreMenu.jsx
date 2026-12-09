import { useEffect, useRef, useState } from 'react'
import { t } from '../i18n/index.js'

/**
 * "…" tugmasi ostidagi kam ishlatiladigan amallar. Qatorda faqat asosiy amal qoladi, qolgani shu yerda.
 * items: [{ label, onClick, danger }]; bo'sh ro'yxatda hech narsa chizilmaydi.
 */
export default function MoreMenu({ items, label = t("Boshqa amallar") }) {
  const [open, setOpen] = useState(false)
  const ref = useRef(null)
  useEffect(() => {
    if (!open) return undefined
    const close = (e) => !ref.current?.contains(e.target) && setOpen(false)
    const onKey = (e) => e.key === 'Escape' && setOpen(false)
    document.addEventListener('mousedown', close)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('mousedown', close)
      document.removeEventListener('keydown', onKey)
    }
  }, [open])
  const visible = items.filter(Boolean)
  if (visible.length === 0) return null
  return (
    <div className="more-menu" ref={ref}>
      <button type="button" className="btn btn-ghost btn-sm more-toggle" aria-haspopup="menu" aria-expanded={open}
        aria-label={label} title={label} onClick={() => setOpen((o) => !o)}>
        <span aria-hidden="true">•••</span>
      </button>
      {open && (
        <div className="more-list" role="menu">
          {visible.map((it) => (
            <button key={it.label} type="button" role="menuitem" className={`more-item${it.danger ? ' is-danger' : ''}`}
              onClick={() => {
                setOpen(false)
                it.onClick()
              }}>
              {it.label}
            </button>
          ))}
        </div>
      )}
    </div>
  )
}
