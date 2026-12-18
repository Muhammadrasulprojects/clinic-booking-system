import { Suspense, useEffect, useState } from 'react'
import BackendStatus from './BackendStatus.jsx'
import BackBar from './BackBar.jsx'
import ForcePasswordChange from './ForcePasswordChange.jsx'
import ErrorBoundary from './ErrorBoundary.jsx'
import Loading from './Loading.jsx'
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { can, useAuth } from '../auth/AuthContext.jsx'
import { useLang } from '../i18n/LangContext.jsx'
import { LANGS, t } from '../i18n/index.js'
import { ROLE_LABELS, homeFor } from '../utils/format.js'
import { trackVisit } from '../utils/visits.js'
import { prefetchFor } from '../prefetch.js'

const NAV = {
  GUEST: [{ to: '/doctors', label: t("Shifokorlar") }],
  PATIENT: [
    { to: '/doctors', label: t("Shifokorlar") },
    { to: '/my/appointments', label: t("Mening qabullarim") },
    { to: '/my/health', label: t("Tibbiy karta") },
    { to: '/profile', label: t("Profil") },
  ],
  DOCTOR: [
    { to: '/doctor', label: t("Qabullar"), end: true },
    { to: '/patients', label: t("Bemorlar") },
    { to: '/doctor/schedule', label: t("Ish jadvali") },
    { to: '/doctor/templates', label: t("Shablonlar") },
    { to: '/doctor/earnings', label: t("Daromad") },
    { to: '/admin/management', label: t("Hisobot"), perm: 'REPORTS', more: true },
    { to: '/profile', label: t("Profil") },
  ],
  // 16.12: admin menyusida havolalar yo'q — hamma bo'lim bosh sahifada (/admin), ichki sahifalarda "← Bosh sahifa" paneli
  ADMIN: [],
  RECEPTIONIST: [
    { to: '/reception', label: t("Registratura"), end: true },
    { to: '/patients', label: t("Bemorlar") },
    { to: '/reception/cash', label: t("Kassa"), perm: 'CASH' },
    { to: '/reception/crm', label: t("Mijozlar"), perm: 'CRM' },
    { to: '/reception/stock', label: t("Ombor"), perm: 'STOCK' },
    { to: '/admin/management', label: t("Hisobot"), perm: 'REPORTS', more: true },
    { to: '/doctors', label: t("Shifokorlar"), more: true },
    { to: '/profile', label: t("Profil"), more: true },
  ],
  // 16.6: kassir faqat kassa bilan, omborchi faqat ombor bilan ishlaydi
  CASHIER: [
    { to: '/reception/cash', label: t("Kassa") },
    { to: '/reception', label: t("Bugungi qabullar"), end: true },
    { to: '/admin/management', label: t("Hisobot"), perm: 'REPORTS' },
    { to: '/profile', label: t("Profil") },
  ],
  WAREHOUSE: [
    { to: '/reception/stock', label: t("Ombor") },
    { to: '/admin/management', label: t("Hisobot"), perm: 'REPORTS' },
    { to: '/profile', label: t("Profil") },
  ],
  LABORANT: [
    { to: '/lab', label: t("Tahlillar") },
    { to: '/patients', label: t("Bemorlar") },
    { to: '/admin/management', label: t("Hisobot"), perm: 'REPORTS' },
    { to: '/profile', label: t("Profil") },
  ],
}


export default function Layout() {
  const { user, logout } = useAuth()
  const { lang, setLang } = useLang()
  const navigate = useNavigate()
  const location = useLocation()
  const [open, setOpen] = useState(false)
  const [nextLang, setNextLang] = useState(null) // bosilgan til: belgi darhol siljiydi, sahifa keyin almashadi
  // Admin belgilagan ruxsat bo'lmasa, menyu bandi ko'rinmaydi (backend ham baribir rad etadi)
  const all = NAV[user?.role ?? 'GUEST'].filter((l) => !l.perm || can(user, l.perm))
  const links = all.filter((l) => !l.more)
  const more = all.filter((l) => l.more)

  // Bosh sahifaning qorong'i 3D qismi ustida sarlavha shaffof va oq matnli; pastga tushilgach odatiy holiga qaytadi
  const isHome = location.pathname === '/'
  const [overHero, setOverHero] = useState(isHome)
  useEffect(() => {
    if (!isHome) {
      setOverHero(false)
      return undefined
    }
    const onScroll = () => setOverHero(window.scrollY < window.innerHeight * 0.82 - 64)
    onScroll()
    window.addEventListener('scroll', onScroll, { passive: true })
    return () => window.removeEventListener('scroll', onScroll)
  }, [isHome])

  useEffect(() => setOpen(false), [location.pathname])
  // Sayt tashriflari statistikasi (anonim, 16.12)
  useEffect(() => trackVisit(location.pathname), [location.pathname])
  // Shu rolga kerakli sahifalar kodi fonda oldindan yuklanadi: menyudan o'tish darhol (16.12)
  useEffect(() => prefetchFor(user?.role), [user?.role])

  const handleLogout = async () => {
    await logout()
    navigate('/')
  }

  return (
    <div className="app">
      <a href="#main" className="skip-link">
        {t("Asosiy qismga o'tish")}
      </a>
      <BackendStatus />
      {user?.demo && (
        <div className="top-banner top-banner-demo" role="status">
          <div className="container">
            <strong>{t("Demo rejim.")}</strong>{' '}
            {t("Bu namunaviy akkaunt: unga hamma kira oladi va kiritilgan ma'lumotlarni boshqa mehmonlar ham ko'radi. Haqiqiy shaxsiy ma'lumot yozmang.")}
          </div>
        </div>
      )}
      {user?.role === 'ADMIN' && !user.twoFactorEnabled && location.pathname !== '/profile' && (
        <div className="top-banner" role="status">
          <div className="container">
            {t("Administrator hisobini himoyalang: ikki bosqichli kirishni yoqing.")}{' '}
            <Link to="/profile#security">{t('Yoqish')}</Link>
          </div>
        </div>
      )}
      <header className={`header${overHero && !open ? ' header-dark' : ''}`}>
        <div className="container header-inner">
          {/* Xodim uchun logotip o'z ish sahifasiga olib boradi (admin — bosh sahifa paneliga), bemor va mehmon — saytga */}
          <Link to={user && user.role !== 'PATIENT' ? homeFor(user.role) : '/'} className="brand">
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
            {more.length > 0 && (
              <details className="nav-more">
                <summary className="nav-link">{t('Yana')}</summary>
                <div className="nav-more-list">
                  {more.map((l) => (
                    <NavLink key={l.to} to={l.to} end={l.end} className="nav-link">
                      {t(l.label)}
                    </NavLink>
                  ))}
                </div>
              </details>
            )}
            {user ? (
              <div className="nav-user">
                <Link to="/profile" className="nav-user-name" title={t('Profil')}>
                  {user.fullName}
                  <small>{ROLE_LABELS[user.role]}</small>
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
            <div className="lang-switch" role="group" aria-label={t('Til')}
              style={{ '--i': Math.max(0, LANGS.findIndex((l) => l.code === (nextLang ?? lang))) }}>
              <span className="lang-pill" aria-hidden="true" />
              {LANGS.map((l) => (
                <button
                  key={l.code}
                  type="button"
                  lang={l.code}
                  title={l.label}
                  aria-pressed={lang === l.code}
                  className={`lang-btn${(nextLang ?? lang) === l.code ? ' is-active' : ''}`}
                  onClick={() => {
                    setNextLang(l.code)
                    setLang(l.code)
                  }}
                >
                  {l.short}
                </button>
              ))}
            </div>
          </nav>
        </div>
      </header>

      {user?.role === 'ADMIN' && !user.mustChangePassword && <BackBar />}

      <main id="main" className="main">
        {/* Sahifa yuklanayotganda menyu joyida qoladi, faqat kontent qismida kutish belgisi chiqadi */}
        <ErrorBoundary resetKey={location.pathname}>
        <Suspense fallback={<Loading />}>
          {/* Har bir sahifa yumshoq paydo bo'ladi (key: yo'l o'zgarganda animatsiya qayta boshlanadi) */}
          <div key={location.pathname} className="page-enter">
            {user?.mustChangePassword ? <ForcePasswordChange /> : <Outlet />}
          </div>
        </Suspense>
        </ErrorBoundary>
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
