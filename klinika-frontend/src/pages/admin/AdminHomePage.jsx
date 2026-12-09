import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { adminApi, labApi, receptionApi, requestApi } from '../../api/endpoints.js'
import { useAuth } from '../../auth/AuthContext.jsx'
import Icon from '../../components/Icon.jsx'
import { formatLongDate, toISODate } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/**
 * Administratorning bosh sahifasi: klinikaning bugungi holati va barcha bo'limlar bitta joyda,
 * uch guruhda (kundalik ish, boshqaruv, sozlamalar). Admin har bir xodimning ishini bajara oladi.
 */
const GROUPS = [
  {
    title: t("Kundalik ish"),
    items: [
      { to: '/reception', icon: 'desk', label: t("Registratura"), hint: t("Bugungi qabullar, bemorni yozish") },
      { to: '/patients', icon: 'users', label: t("Bemorlar"), hint: t("Tibbiy karta, oila a'zolari") },
      { to: '/reception/cash', icon: 'cash', label: t("Kassa"), hint: t("To'lov, qaytarish, smena") },
      { to: '/lab', icon: 'flask', label: t("Laboratoriya"), hint: t("Tahlil navbati va natijalar") },
      { to: '/reception/crm', icon: 'heart', label: t("Mijozlar"), hint: t("Qayta chaqirish, eslatmalar") },
      { to: '/admin/stock', icon: 'box', label: t("Ombor"), hint: t("Dori va materiallar qoldig'i") },
      { to: '/admin/appointments', icon: 'calendar', label: t("Barcha qabullar"), hint: t("Qidiruv va filtrlar") },
      { to: '/queue', icon: 'screen', label: t("Navbat ekrani"), hint: t("Kutish zalidagi televizor uchun") },
    ],
  },
  {
    title: t("Boshqaruv"),
    items: [
      { to: '/admin/management', icon: 'chart', label: t("Rahbar hisoboti"), hint: t("Asosiy ko'rsatkichlar") },
      { to: '/admin/requests', icon: 'inbox', label: t("So'rovlar"), hint: t("Shifokorlarning o'zgartirish so'rovlari"), badge: 'requests' },
      { to: '/admin/finance', icon: 'wallet', label: t("Moliya"), hint: t("Tushum, maosh, smenalar, NPS") },
      { to: '/admin/stats', icon: 'pulse', label: t("Statistika"), hint: t("Qabullar va shifokorlar") },
      { to: '/admin/audit', icon: 'list', label: t("Jurnal"), hint: t("Kim, qachon, nima qildi") },
    ],
  },
  {
    title: t("Sozlamalar"),
    items: [
      { to: '/admin/doctors', icon: 'doctor', label: t("Shifokorlar"), hint: t("Profil, jadval, ta'til") },
      { to: '/admin/services', icon: 'tag', label: t("Xizmatlar"), hint: t("Narxlar va paketlar") },
      { to: '/admin/marketing', icon: 'tag', label: t("Promo-kodlar"), hint: t("Chegirmalar") },
      { to: '/admin/specialties', icon: 'settings', label: t("Mutaxassisliklar"), hint: t("Yo'nalishlar va klinika sozlamalari") },
      { to: '/admin/users', icon: 'key', label: t("Akkauntlar"), hint: t("Xodimlar, ruxsatlar, parollar") },
      { to: '/admin/system', icon: 'server', label: t("Tizim"), hint: t("Zaxira nusxa, xatolar, jurnal arxivi") },
    ],
  },
]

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
    return () => {
      live = false
    }
  }, [])

  const pulse = [
    { to: '/reception', value: stats.today, label: t("bugungi qabul") },
    { to: '/lab', value: stats.lab, label: t("tahlil navbatda") },
    { to: '/admin/requests', value: stats.requests, label: t("so'rov kutmoqda"), alert: stats.requests > 0 },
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

      {GROUPS.map((g) => (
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
