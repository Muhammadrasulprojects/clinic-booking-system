import { Suspense, useEffect, useState } from 'react'
import { requestApi } from '../api/endpoints.js'
import BackendStatus from './BackendStatus.jsx'
import ForcePasswordChange from './ForcePasswordChange.jsx'
import ErrorBoundary from './ErrorBoundary.jsx'
import { useLive } from '../hooks/useLive.js'
import Loading from './Loading.jsx'
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { can, useAuth } from '../auth/AuthContext.jsx'
import { useLang } from '../i18n/LangContext.jsx'
import { LANGS, t } from '../i18n/index.js'
import { ROLE_LABELS } from '../utils/format.js'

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
  ADMIN: [
    // Hammasi bosh sahifada (/admin) guruhlab ko'rsatilgan; menyuda faqat eng ko'p ishlatiladiganlari
    { to: '/admin', label: t("Bosh sahifa"), end: true },
    { to: '/reception', label: t("Registratura"), end: true },
    { to: '/patients', label: t("Bemorlar") },
    { to: '/lab', label: t("Laboratoriya"), more: true },
    { to: '/admin/management', label: t("Hisobot") },
    { to: '/admin/requests', label: t("So'rovlar"), badge: 'requests' },
    { to: '/reception/cash', label: t("Kassa"), more: true },
    { to: '/reception/crm', label: t("Mijozlar"), more: true },
    { to: '/admin/appointments', label: t("Barcha qabullar"), more: true },
    { to: '/admin/finance', label: t("Moliya"), more: true },
    { to: '/admin/stats', label: t("Statistika"), more: true },
    { to: '/admin/stock', label: t("Ombor"), more: true },
    { to: '/admin/doctors', label: t("Shifokorlar"), more: true },
    { to: '/admin/services', label: t("Xizmatlar"), more: true },
    { to: '/admin/marketing', label: t("Promo-kodlar"), more: true },
    { to: '/admin/specialties', label: t("Sozlamalar"), more: true },
    { to: '/admin/users', label: t("Akkauntlar"), more: true },
    { to: '/admin/audit', label: t("Jurnal"), more: true },
    { to: '/admin/system', label: t("Tizim"), more: true },
  ],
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
  const [pending, setPending] = useState(0)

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

  // Administratorga kutilayotgan so'rovlar soni nishonchada ko'rinadi (yangi so'rov kelishi bilan)
  const [requestsVersion, setRequestsVersion] = useState(0)
  useLive(user?.role === 'ADMIN' ? 'requests' : null, () => setRequestsVersion((v) => v + 1))
  useEffect(() => {
    if (user?.role !== 'ADMIN') return undefined
    let live = true
    requestApi.count().then((c) => live && setPending(c.pending)).catch(() => {})
    return () => {
      live = false
    }
  }, [user?.role, location.pathname, requestsVersion])

  useEffect(() => setOpen(false), [location.pathname])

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
                {l.badge === 'requests' && pending > 0 && <span className="nav-badge">{pending}</span>}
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
