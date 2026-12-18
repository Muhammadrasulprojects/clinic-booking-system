import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { adminApi, labApi, receptionApi, requestApi } from '../../api/endpoints.js'
import { useAuth } from '../../auth/AuthContext.jsx'
import Icon from '../../components/Icon.jsx'
import { formatLongDate, toISODate } from '../../utils/format.js'
import { t } from '../../i18n/index.js'
import { ADMIN_GROUPS } from './sections.js'

/**
 * Administratorning bosh sahifasi: klinikaning bugungi holati va barcha bo'limlar bitta joyda,
 * uch guruhda (kundalik ish, boshqaruv, sozlamalar). Admin har bir xodimning ishini bajara oladi.
 * 16.12: yuqori menyuda havolalar yo'q — hamma bo'lim shu yerda, ichki sahifalarda "← Bosh sahifa" paneli bor.
 */
export default function AdminHomePage() {
  const { user } = useAuth()
  const [stats, setStats] = useState({})

  // Uchta yengil so'rov; biri ishlamasa ham sahifa ochiladi (raqam o'rnida "—")
  useEffect(() => {
    let live = true
    const set = (key) => (value) => live && setStats((s) => ({ ...s, [key]: value }))
    receptionApi.appointments(toISODate(new Date())).then((list) => set('today')(list.length)).catch(() => {})
    labApi.queue().then((list) => set('lab')(list.length)).catch(() => {})
    requestApi.count().then((c) => set('requests')(c.pending)).catch(() => {})
    adminApi.errorCount().then((c) => set('errors')(c.open)).catch(() => {})
    adminApi.mailSettings().then((m) => set('mail')(m)).catch(() => {})
    adminApi.visits(7).then((v) => set('visitors')(v.todayVisitors)).catch(() => {})
    return () => {
      live = false
    }
  }, [])

  const pulse = [
    { to: '/reception', value: stats.today, label: t("bugungi qabul") },
    { to: '/lab', value: stats.lab, label: t("tahlil navbatda") },
    { to: '/admin/requests', value: stats.requests, label: t("so'rov kutmoqda"), alert: stats.requests > 0 },
    { to: '/admin/stats', value: stats.visitors, label: t("bugun saytga kirdi") },
    ...(stats.errors > 0 ? [{ to: '/admin/system', value: stats.errors, label: t("ochiq xato"), alert: true }] : []),
  ]

  return (
    <div className="container page admin-home">
      <header className="admin-hero">
        <p className="eyebrow">{formatLongDate(new Date())}</p>
        <h1>{t("Xush kelibsiz, {0}", { 0: user.fullName })}</h1>
        <div className="pulse-row">
          {pulse.map((p) => (
            <Link key={p.to} to={p.to} className={`pulse-item${p.alert ? ' is-alert' : ''}`}>
              <strong>{p.value ?? '—'}</strong>
              <span>{p.label}</span>
            </Link>
          ))}
        </div>
      </header>

      {stats.mail && !stats.mail.ready && (
        <div className="alert alert-info admin-notice" role="status">
          <span>
            {t("Email sozlanmagan: bemorlar emailni tasdiqlamasdan ro'yxatdan o'tmoqda, parolni email orqali tiklab bo'lmaydi.")}{' '}
            <Link to="/admin/system#email">{t('Sozlash')}</Link>
          </span>
        </div>
      )}

      {ADMIN_GROUPS.map((g) => (
        <section key={g.title} className="tile-group">
          <h2 className="group-title">{g.title}</h2>
          <div className="tile-grid">
            {g.items.map((it) => (
              <Link key={it.to} to={it.to} className="tile">
                <span className="tile-icon"><Icon name={it.icon} /></span>
                <span className="tile-text">
                  <strong>
                    {it.label}
                    {it.badge === 'requests' && stats.requests > 0 && <span className="nav-badge">{stats.requests}</span>}
                  </strong>
                  <small>{it.hint}</small>
                </span>
                <Icon name="arrow" className="icon tile-arrow" />
              </Link>
            ))}
          </div>
        </section>
      ))}
    </div>
  )
}
