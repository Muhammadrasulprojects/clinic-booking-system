import { NavLink } from 'react-router-dom'
import { t } from '../i18n/index.js'

/** Bemorning tibbiy bo'limi ichki menyusi. */
export default function RecordsTabs() {
  const cls = ({ isActive }) => `tab${isActive ? ' is-active' : ''}`
  return (
    <nav className="tabs tabs-flat" aria-label={t('Tibbiy karta')}>
      <NavLink to="/my/records" className={cls}>{t('Xulosalar')}</NavLink>
      <NavLink to="/my/results" className={cls}>{t('Natijalar jadvali')}</NavLink>
      <NavLink to="/my/medications" className={cls}>{t('Dori eslatmasi')}</NavLink>
    </nav>
  )
}
