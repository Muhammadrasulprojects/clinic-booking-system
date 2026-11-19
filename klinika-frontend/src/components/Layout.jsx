import { useEffect, useState } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext.jsx'
import { useLang } from '../i18n/LangContext.jsx'
import { LANGS, t } from '../i18n/index.js'

const NAV = {
  GUEST: [{ to: '/doctors', label: 'Shifokorlar' }],
  PATIENT: [
    { to: '/doctors', label: 'Shifokorlar' },
    { to: '/my/appointments', label: 'Mening qabullarim' },
    { to: '/my/records', label: 'Tibbiy karta' },
    { to: '/profile', label: 'Profil' },
  ],
  DOCTOR: [
    { to: '/doctor', label: 'Qabullar', end: true },
    { to: '/doctor/schedule', label: 'Ish jadvali' },
    { to: '/doctor/templates', label: 'Shablonlar' },
    { to: '/doctor/earnings', label: 'Daromad' },
    { to: '/profile', label: 'Profil' },
  ],
  ADMIN: [
    { to: '/admin/stats', label: 'Statistika' },
    { to: '/admin/finance', label: 'Moliya' },
    { to: '/admin/stock', label: 'Ombor' },
    { to: '/admin/appointments', label: 'Qabullar' },
    { to: '/admin/doctors', label: 'Shifokorlar' },
    { to: '/admin/specialties', label: 'Sozlamalar' },
    { to: '/admin/users', label: 'Akkauntlar' },
    { to: '/admin/audit', label: 'Jurnal' },
  ],
  RECEPTIONIST: [
    { to: '/reception', label: 'Registratura', end: true },
    { to: '/reception/cash', label: 'Kassa' },
    { to: '/reception/stock', label: 'Ombor' },
    { to: '/doctors', label: 'Shifokorlar' },
    { to: '/profile', label: 'Profil' },
  ],
  LABORANT: [
    { to: '/lab', label: 'Tahlillar' },
    { to: '/profile', label: 'Profil' },
  ],
}

const ROLE_NAME = { PATIENT: 'Bemor', DOCTOR: 'Shifokor', ADMIN: 'Administrator', RECEPTIONIST: 'Registrator', LABORANT: 'Laborant' }

export default function Layout() {
  const { user, logout } = useAuth()
  const { lang, setLang } = useLang()
  const navigate = useNavigate()
  const location = useLocation()
  const [open, setOpen] = useState(false)
  const links = NAV[user?.role ?? 'GUEST']

  useEffect(() => setOpen(false), [location.pathname])

  const handleLogout = () => {
    logout()
    navigate('/')
  }

  return (
    <div className="app">
      <a href="#main" className="skip-link">
        {t("Asosiy qismga o'tish")}
      </a>
      <header className="header">
        <div className="container header-inner">
          <Link to="/" className="brand">
            <span className="brand-mark" aria-hidden="true" />
            {t('BaxaMed klinikasi')}
          </Link>

          <button
            type="button"
            className="menu-toggle"
            aria-expanded={open}
            aria-controls="main-nav"
            onClick={() => setOpen((o) => !o)}
          >
            {open ? t('Yopish') : t('Menyu')}
          </button>

          <nav id="main-nav" className={`nav${open ? ' nav-open' : ''}`}>
            {links.map((l) => (
              <NavLink key={l.to} to={l.to} end={l.end} className="nav-link">
                {t(l.label)}
              </NavLink>
            ))}
            {user ? (
              <div className="nav-user">
                <Link to="/profile" className="nav-user-name" title={t('Profil')}>
                  {user.fullName}
                  <small>{t(ROLE_NAME[user.role])}</small>
                </Link>
                <button type="button" className="btn btn-ghost btn-sm" onClick={handleLogout}>
                  {t('Chiqish')}
                </button>
              </div>
            ) : (
              <div className="nav-user">
                <NavLink to="/login" className="nav-link">
                  {t('Kirish')}
                </NavLink>
                <Link to="/register" className="btn btn-primary btn-sm">
                  {t("Ro'yxatdan o'tish")}
                </Link>
              </div>
            )}
            <div className="lang-switch" role="group" aria-label={t('Til')}>
              {LANGS.map((l) => (
                <button
                  key={l.code}
                  type="button"
                  lang={l.code}
                  title={l.label}
                  aria-pressed={lang === l.code}
                  className={`lang-btn${lang === l.code ? ' is-active' : ''}`}
                  onClick={() => setLang(l.code)}
                >
                  {l.short}
                </button>
              ))}
            </div>
          </nav>
        </div>
      </header>

      <main id="main" className="main">
        <Outlet />
      </main>

      <footer className="footer">
        <div className="container footer-inner">
          <span>{t('BaxaMed klinikasi, Toshkent')}</span>
          <span>+998 71 200 00 00</span>
        </div>
      </footer>
    </div>
  )
}
