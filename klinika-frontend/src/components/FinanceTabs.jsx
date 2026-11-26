import { NavLink } from 'react-router-dom'
import { t } from '../i18n/index.js'
import { useAuth } from '../auth/AuthContext.jsx'

/** Moliya bo'limining ichki menyusi: hisobotlar, ish haqi, kassa smenalari va bemor baholari. */
export default function FinanceTabs() {
  const { user } = useAuth()
  const cls = ({ isActive }) => `tab${isActive ? ' is-active' : ''}`
  // Hisobot ruxsati berilgan xodim ish haqi, smenalar va baholarni ko'rmaydi (ular faqat admin uchun)
  if (user?.role !== 'ADMIN') return null
  return (
    <nav className="tabs tabs-flat finance-tabs" aria-label={t("Moliya")}>
      <NavLink to="/admin/finance/reports" className={cls}>{t("Hisobotlar")}</NavLink>
      <NavLink to="/admin/finance/payroll" className={cls}>{t("Ish haqi")}</NavLink>
      <NavLink to="/admin/finance/shifts" className={cls}>{t("Smenalar")}</NavLink>
      <NavLink to="/admin/finance/nps" className={cls}>{t("Baholar")}</NavLink>
    </nav>
  )
}
