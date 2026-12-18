import { useState } from 'react'
import { NavLink } from 'react-router-dom'
import { t } from '../i18n/index.js'
import MedicalSummaryDialog from './MedicalSummaryDialog.jsx'

/** Tibbiy karta yorliqlari: Umumiy, Tashriflar, Tahlillar, Dorilar, Ma'lumotnomalar, To'lovlar. Har birida o'z narsasi, takrorlanmaydi. */
export default function RecordsTabs() {
  const cls = ({ isActive }) => `tab${isActive ? ' is-active' : ''}`
  const [open, setOpen] = useState(false)
  return (
    <div className="records-bar">
      <nav className="tabs tabs-flat" aria-label={t('Tibbiy karta')}>
        <NavLink to="/my/health" className={cls}>{t('Umumiy')}</NavLink>
        <NavLink to="/my/records" className={cls}>{t('Tashriflar')}</NavLink>
        <NavLink to="/my/results" className={cls}>{t('Tahlillar')}</NavLink>
        <NavLink to="/my/medications" className={cls}>{t('Dorilar')}</NavLink>
        <NavLink to="/my/certificates" className={cls}>{t("Ma'lumotnomalar")}</NavLink>
        <NavLink to="/my/payments" className={cls}>{t("To'lovlar")}</NavLink>
      </nav>
      <button type="button" className="btn btn-ghost btn-sm" onClick={() => setOpen(true)}>
        {t("Tibbiy ko'chirma (PDF)")}
      </button>
      {open && <MedicalSummaryDialog onClose={() => setOpen(false)} />}
    </div>
  )
}
