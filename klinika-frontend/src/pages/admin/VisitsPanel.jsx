import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Kpi from '../../components/Kpi.jsx'
import Alert from '../../components/Alert.jsx'
import Loading from '../../components/Loading.jsx'
import { formatDayMonth } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

// Sahifa yo'llarini odamga tushunarli nomga aylantirish (statistikada "/doctors/:id" emas, "Shifokor sahifasi")
const PAGES = {
  '/': () => t("Bosh sahifa"),
  '/doctors': () => t("Shifokorlar ro'yxati"),
  '/doctors/:id': () => t("Shifokor sahifasi"),
  '/login': () => t("Kirish"),
  '/register': () => t("Ro'yxatdan o'tish"),
  '/my/appointments': () => t("Mening qabullarim"),
  '/my/health': () => t("Tibbiy karta"),
  '/profile': () => t("Profil"),
  '/verify/:token': () => t("Ma'lumotnoma tekshiruvi"),
  '/queue': () => t("Navbat ekrani"),
}
const DEVICES = { mobile: () => t("Telefon"), desktop: () => t("Kompyuter"), tablet: () => t("Planshet") }
const AUDIENCE = { GUEST: () => t("Mehmonlar"), PATIENT: () => t("Bemorlar"), STAFF: () => t("Xodimlar") }

/**
 * Sayt tashriflari (16.12): bugun, kecha, hozir saytda; davr bo'yicha tashrifchilar va sahifa ochilishlari,
 * kunlik grafik, eng ko'p ochilgan sahifalar, qurilmalar, qayerdan kelishgan, yangi va qaytgan tashrifchilar.
 */
export default function VisitsPanel({ days }) {
  const { data, error, loading } = useLoad(() => adminApi.visits(days), [days], `admin:visits:${days}`)
  return (
    <section className="panel stack visits" aria-labelledby="visits-title">
      <div className="page-head">
        <h2 id="visits-title" className="h3">{t("Sayt tashriflari")}</h2>
        {data && (
          <span className="online-pill" title={t("So'nggi 5 daqiqada saytda bo'lganlar")}>
            <span className="online-dot" aria-hidden="true" />{t("Hozir saytda: {0}", { 0: data.online })}
          </span>
        )}
      </div>
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : data && (
        <div className={loading ? 'is-refreshing' : ''}>
          <dl className="kpis">
            <Kpi label={t("Bugun")} value={data.todayVisitors} hint={t("{0} sahifa ochildi · kecha {1}", { 0: data.todayViews, 1: data.yesterdayVisitors })} />
            <Kpi label={t("{0} kunda tashrifchilar", { 0: data.days })} value={data.periodVisitors} hint={t("{0} sahifa ochildi", { 0: data.periodViews })} />
            <Kpi label={t("Yangi / qaytgan")} value={`${data.newVisitors} / ${data.returningVisitors}`} hint={t("bir kishiga {0} sahifa", { 0: data.viewsPerVisitor })} />
          </dl>
          <VisitsChart daily={data.daily} />
          <div className="stats-grid visits-grid">
            <Bars title={t("Eng ko'p ochilgan sahifalar")} rows={data.pages.map((r) => ({ label: PAGES[r.label]?.() ?? r.label, value: r.value }))} />
            <Bars title={t("Qurilmalar")} rows={data.devices.map((r) => ({ label: DEVICES[r.label]?.() ?? r.label, value: r.value }))} />
            <Bars title={t("Kimlar")} rows={data.audience.map((r) => ({ label: AUDIENCE[r.label]?.() ?? r.label, value: r.value }))} />
            <Bars title={t("Qayerdan kelishgan")} rows={data.referrers.map((r) => ({ label: r.label, value: r.value }))}
              empty={t("Hammasi to'g'ridan-to'g'ri (manzilni yozib yoki saqlangan havoladan)")} />
          </div>
          <p className="muted small">{t("Anonim hisob: ism, telefon yoki IP saqlanmaydi; qidiruv botlari va “kuzatmang” sozlamasi yoqilgan brauzerlar sanalmaydi.")}</p>
        </div>
      )}
    </section>
  )
}

function VisitsChart({ daily }) {
  const max = Math.max(1, ...daily.map((d) => d.visitors))
  const total = daily.reduce((s, d) => s + d.visitors, 0)
  if (total === 0) return <p className="muted">{t("Bu davrda tashriflar hali yo'q.")}</p>
  const labelEvery = Math.ceil(daily.length / 8)
  return (
    <div className="chart">
      <div className="chart-max muted small">{max}</div>
      <div className="chart-bars" role="img" aria-label={t("Kunlik tashrifchilar, eng ko'pi {0}", { 0: max })}>
        {daily.map((d) => (
          <div key={d.date} className="chart-col" title={t("{0}: {1} kishi, {2} sahifa", { 0: formatDayMonth(d.date), 1: d.visitors, 2: d.views })}>
            <div className="chart-bar chart-bar-visits" style={{ height: `${(d.visitors / max) * 100}%` }} />
          </div>
        ))}
      </div>
      <div className="chart-axis">
        {daily.map((d, i) => (
          <span key={d.date}>{i % labelEvery === 0 ? formatDayMonth(d.date).split('-')[0] : ''}</span>
        ))}
      </div>
    </div>
  )
}

function Bars({ title, rows, empty }) {
  const max = Math.max(1, ...rows.map((r) => r.value))
  return (
    <div>
      <h3 className="h4">{title}</h3>
      {rows.length === 0 ? <p className="muted small">{empty ?? t("Ma'lumot yo'q.")}</p> : (
        <ul className="hbars">
          {rows.map((r) => (
            <li key={r.label}>
              <span className="hbar-label" title={r.label}>{r.label}</span>
              <span className="hbar-track"><span className="hbar-fill" style={{ width: `${(r.value / max) * 100}%` }} /></span>
              <span className="hbar-value">{r.value}</span>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
