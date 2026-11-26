import { useEffect, useState } from 'react'
import { doctorPanelApi } from '../../api/endpoints.js'
import Field from '../../components/Field.jsx'
import { t } from '../../i18n/index.js'

/** XKT-10 kodi: kod yoki kasallik nomi yozilsa, ma'lumotnomadan mos variantlar chiqadi. */

export function Icd10Field({ value, error, onChange, onPick }) {
  const [options, setOptions] = useState([])
  const [open, setOpen] = useState(false)

  useEffect(() => {
    const q = value.trim()
    if (!open || q.length < 2) {
      setOptions([])
      return
    }
    let cancelled = false
    const timer = setTimeout(() => {
      doctorPanelApi.icd10(q).then((list) => !cancelled && setOptions(list)).catch(() => {})
    }, 250)
    return () => {
      cancelled = true
      clearTimeout(timer)
    }
  }, [value, open])

  return (
    <div className="icd-field">
      <Field label={t("XKT-10 kodi")} name="icd10Code" value={value} error={error} autoComplete="off"
        placeholder={t("Kod yoki kasallik nomini yozing: I10, gipertenziya")}
        hint={t("Ixtiyoriy. Ro'yxatdan tanlang yoki kodni o'zingiz yozing")}
        onChange={(e) => { setOpen(true); onChange(e.target.value) }} />
      {open && options.length > 0 && (
        <ul className="pick-list">
          {options.map((c) => (
            <li key={c.code}>
              <button type="button" className="icd-option" onClick={() => { setOpen(false); onPick(c) }}>
                <strong>{c.code}</strong>
                <span>{c.name}</span>
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
