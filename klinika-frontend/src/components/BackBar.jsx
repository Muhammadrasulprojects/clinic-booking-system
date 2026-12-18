import { Link, useLocation } from 'react-router-dom'
import Icon from './Icon.jsx'
import { adminSectionFor } from '../pages/admin/sections.js'
import { t } from '../i18n/index.js'

/**
 * Administrator uchun (16.12): bosh sahifadan boshqa har bir sahifa tepasida yopishqoq panel —
 * katta "← Bosh sahifa" tugmasi va qaysi bo'limda turgani (ichki sahifada bo'lim nomi ham havola).
 */
export default function BackBar() {
  const { pathname } = useLocation()
  if (pathname === '/admin' || pathname === '/') return null
  const section = adminSectionFor(pathname)
  return (
    <nav className="backbar" aria-label={t("Sahifa yo'li")}>
      <div className="container backbar-inner">
        <Link to="/admin" className="backbar-home">
          <Icon name="back" />
          <span>{t("Bosh sahifa")}</span>
        </Link>
        {section && (
          <ol className="backbar-trail">
            {section.parent && (
              <li><Link to={section.parent.to}>{section.parent.label}</Link></li>
            )}
            <li>
              {section.deeper ? <Link to={section.to}>{section.label}</Link> : <span aria-current="page">{section.label}</span>}
            </li>
          </ol>
        )}
      </div>
    </nav>
  )
}
