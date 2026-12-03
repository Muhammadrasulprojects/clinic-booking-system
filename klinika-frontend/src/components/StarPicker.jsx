import { useId, useState } from 'react'
import { t } from '../i18n/index.js'

const LABELS = { 1: "Juda yomon", 2: "Yomon", 3: "O'rtacha", 4: "Yaxshi", 5: "A'lo" }
// Tarjima ro'yxatiga tushishi uchun (i18n extract): t("Juda yomon") t("Yomon") t("O'rtacha") t("Yaxshi") t("A'lo")

/** 1–5 yulduzcha tanlash (shifokorga baho). Klaviatura bilan ham ishlaydi. */
export default function StarPicker({ value, onChange, legend = t('Baho') }) {
  const [hover, setHover] = useState(0)
  const name = useId()
  const shown = hover || value
  return (
    <fieldset className="star-picker" onMouseLeave={() => setHover(0)}>
      <legend>{legend}</legend>
      <div className="star-picker-row">
        {[1, 2, 3, 4, 5].map((i) => (
          <label key={i} className={i <= shown ? 'is-on' : ''} onMouseEnter={() => setHover(i)}>
            <input type="radio" name={name} value={i} checked={value === i} onChange={() => onChange(i)}
              className="visually-hidden" />
            <span aria-hidden="true">★</span>
            <span className="visually-hidden">{i} — {t(LABELS[i])}</span>
          </label>
        ))}
        <span className="star-picker-label">{shown ? t(LABELS[shown]) : t('Yulduzchani tanlang')}</span>
      </div>
    </fieldset>
  )
}
