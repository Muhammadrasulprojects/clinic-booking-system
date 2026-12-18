import { useEffect, useId, useState } from 'react'
import { doctorPanelApi } from '../../api/endpoints.js'
import Field from '../../components/Field.jsx'
import { t } from '../../i18n/index.js'

/**
 * XKT-10 kodi: kod (I10, J06.9) yoki kasallik nomi o'zbek, rus yoki ingliz tilida yozilsa, ma'lumotnomadan mos
 * variantlar chiqadi (16.11: ~270 kod, uch tilda). Klaviatura: ↑/↓ tanlash, Enter qo'yish, Esc yopish.
 * Qidiruv xatosi va "topilmadi" holati ko'rinadi (avval jim qolardi).
 */
export function Icd10Field({ value, error, onChange, onPick }) {
  const [options, setOptions] = useState([])
  const [open, setOpen] = useState(false)
  const [status, setStatus] = useState('idle') // idle | loading | done | error
  const [active, setActive] = useState(-1)
  const listId = useId()

  useEffect(() => {
    const q = value.trim()
    if (!open || q.length < 2) {
      setOptions([])
      setStatus('idle')
      return
    }
    let cancelled = false
    setStatus('loading')
    const timer = setTimeout(() => {
      doctorPanelApi.icd10(q)
        .then((list) => {
          if (cancelled) return
          setOptions(list ?? [])
          setActive(-1)
          setStatus('done')
        })
        .catch(() => !cancelled && setStatus('error'))
    }, 250)
    return () => {
      cancelled = true
      clearTimeout(timer)
    }
  }, [value, open])

  const pick = (c) => {
    setOpen(false)
    setOptions([])
    onPick(c)
  }

  const onKeyDown = (e) => {
    if (!open || options.length === 0) return
    if (e.key === 'ArrowDown') {
      e.preventDefault()
      setActive((i) => (i + 1) % options.length)
    } else if (e.key === 'ArrowUp') {
      e.preventDefault()
      setActive((i) => (i <= 0 ? options.length - 1 : i - 1))
    } else if (e.key === 'Enter' && active >= 0) {
      e.preventDefault()
      pick(options[active])
    } else if (e.key === 'Escape') {
      e.stopPropagation()
      setOpen(false)
    }
  }

  const showPanel = open && value.trim().length >= 2 && status !== 'idle'

  return (
    <div className="icd-field" onKeyDown={onKeyDown}>
      <Field label={t("XKT-10 kodi")} name="icd10Code" value={value} error={error} autoComplete="off"
        placeholder={t("Kod yoki kasallik nomini yozing: I10, gipertenziya")}
        hint={t("Ixtiyoriy. Kod yoki nomni (o'zbek, rus, ingliz) yozib, ro'yxatdan tanlang")}
        role="combobox" aria-expanded={showPanel && options.length > 0} aria-controls={listId} aria-autocomplete="list"
        onFocus={() => setOpen(true)}
        onChange={(e) => { setOpen(true); onChange(e.target.value) }} />
      {showPanel && (
        status === 'loading' && options.length === 0 ? <p className="icd-status muted small">{t("Qidirilmoqda")}</p>
          : status === 'error' ? <p className="icd-status small">{t("Ro'yxatni yuklab bo'lmadi. Kodni o'zingiz yozishingiz mumkin.")}</p>
            : options.length === 0 ? <p className="icd-status muted small">{t("Mos kod topilmadi. Boshqa so'z bilan yoki kod bilan qidiring (masalan, J06).")}</p>
              : (
                <ul className="pick-list icd-list" id={listId} role="listbox">
                  {options.map((c, i) => (
                    <li key={c.code} role="option" aria-selected={i === active}>
                      <button type="button" className={`icd-option${i === active ? ' is-active' : ''}`}
                        onMouseDown={(e) => e.preventDefault()} onClick={() => pick(c)}>
                        <strong>{c.code}</strong>
                        <span>{c.name}</span>
                      </button>
                    </li>
                  ))}
                </ul>
              )
      )}
    </div>
  )
}
