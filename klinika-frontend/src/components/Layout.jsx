import { useEffect, useState } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext.jsx'

const NAV = {
  GUEST: [{ to: '/doctors', label: 'Shifokorlar' }],
  PATIENT: [
    { to: '/doctors', label: 'Shifokorlar' },
    { to: '/my/appointments', label: 'Mening qabullarim' },
    { to: '/profile', label: 'Profil' },
  ],
  DOCTOR: [
    { to: '/doctor', label: 'Qabullar', end: true },
    { to: '/doctor/schedule', label: 'Ish jadvali' },
    { to: '/profile', label: 'Profil' },
  ],
  ADMIN: [
    { to: '/admin/stats', label: 'Statistika' },
    { to: '/admin/appointments', label: 'Qabullar' },
    { to: '/admin/doctors', label: 'Shifokorlar' },
    { to: '/admin/specialties', label: 'Mutaxassisliklar' },
    { to: '/admin/users', label: 'Akkauntlar' },
  ],
  RECEPTIONIST: [
    { to: '/reception', label: 'Registratura' },
    { to: '/doctors', label: 'Shifokorlar' },
    { to: '/profile', label: 'Profil' },
  ],
}

const ROLE_NAME = { PATIENT: 'Bemor', DOCTOR: 'Shifokor', ADMIN: 'Administrator', RECEPTIONIST: 'Registrator' }

export default function Layout() {
  const { user, logout } = useAuth()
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
        Asosiy qismga o'tish
      </a>
      <header className="header">
        <div className="container header-inner">
          <Link to="/" className="brand">
            <span className="brand-mark" aria-hidden="true" />
            BaxaMed klinikasi
          </Link>

          <button
            type="button"
            className="menu-toggle"
            aria-expanded={open}
            aria-controls="main-nav"
            onClick={() => setOpen((o) => !o)}
          >
            {open ? 'Yopish' : 'Menyu'}
          </button>

          <nav id="main-nav" className={`nav${open ? ' nav-open' : ''}`}>
            {links.map((l) => (
              <NavLink key={l.to} to={l.to} end={l.end} className="nav-link">
                {l.label}
              </NavLink>
            ))}
            {user ? (
              <div className="nav-user">
                <Link to="/profile" className="nav-user-name" title="Profil">
                  {user.fullName}
                  <small>{ROLE_NAME[user.role]}</small>
                </Link>
                <button type="button" className="btn btn-ghost btn-sm" onClick={handleLogout}>
                  Chiqish
                </button>
              </div>
            ) : (
              <div className="nav-user">
                <NavLink to="/login" className="nav-link">
                  Kirish
                </NavLink>
                <Link to="/register" className="btn btn-primary btn-sm">
                  Ro'yxatdan o'tish
                </Link>
              </div>
            )}
          </nav>
        </div>
      </header>

      <main id="main" className="main">
        <Outlet />
      </main>

      <footer className="footer">
        <div className="container footer-inner">
          <span>BaxaMed klinikasi, Toshkent</span>
          <span>+998 71 200 00 00</span>
        </div>
      </footer>
    </div>
  )
}
