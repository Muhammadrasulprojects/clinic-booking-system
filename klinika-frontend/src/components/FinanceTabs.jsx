import { NavLink } from 'react-router-dom'

/** Moliya bo'limining ichki menyusi: hisobotlar, ish haqi, kassa smenalari va bemor baholari. */
export default function FinanceTabs() {
  const cls = ({ isActive }) => `tab${isActive ? ' is-active' : ''}`
  return (
    <nav className="tabs tabs-flat finance-tabs" aria-label="Moliya">
      <NavLink to="/admin/finance/reports" className={cls}>Hisobotlar</NavLink>
      <NavLink to="/admin/finance/payroll" className={cls}>Ish haqi</NavLink>
      <NavLink to="/admin/finance/shifts" className={cls}>Smenalar</NavLink>
      <NavLink to="/admin/finance/nps" className={cls}>Baholar</NavLink>
    </nav>
  )
}
