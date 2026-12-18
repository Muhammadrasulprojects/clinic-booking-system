import { useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useReportDemo } from '../../utils/reportWorld.js'
import WorldSwitch from '../../components/WorldSwitch.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import VisitsPanel from './VisitsPanel.jsx'
import { STATUS, addDays, formatDayMonth, formatMoney, toISODate } from '../../utils/format.js'
import { t, td } from '../../i18n/index.js'

const PERIODS = [
  { days: 7, label: t("7 kun") },
  { days: 30, label: t("30 kun") },
  { days: 90, label: t("90 kun") },
]

export default function AdminStatsPage() {
  const [days, setDays] = useState(30)
  const to = toISODate(new Date())
  const from = toISODate(addDays(new Date(), -(days - 1)))
  const [demo] = useReportDemo()
  const { data, error, loading } = useLoad(() => adminApi.stats(from, to), [from, to, demo], `admin:stats:${demo}`)

  return (
    <div className="container page">
      <div className="page-head">
        <h1>{t("Statistika")}</h1>
        <div className="tabs tabs-flat" role="tablist" aria-label={t("Davr")}>
          {PERIODS.map((p) => (
            <button key={p.days} type="button" role="tab" aria-selected={days === p.days}
              className={`tab${days === p.days ? ' is-active' : ''}`} onClick={() => setDays(p.days)}>
              {p.label}
            </button>
          ))}
        </div>
      </div>

      <VisitsPanel days={days} />

      <WorldSwitch />
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : data && (
        <div className={`stats${loading ? ' is-refreshing' : ''}`}>
          <p className="muted">
            {t("{0} – {1}. Qabul belgilangan sana bo'yicha hisoblanadi.", { 0: formatDayMonth(data.from), 1: formatDayMonth(data.to) })}
          </p>

          <dl className="kpis">
            <Kpi label={t("Jami qabullar")} value={data.totalAppointments} />
            <Kpi label={t("O'tkazildi")} value={data.byStatus.COMPLETED} />
            <Kpi label={t("Bekor qilish")} value={`${data.cancellationRate}%`} hint={t("{0} ta qabul", { 0: data.byStatus.CANCELLED })} />
            <Kpi label={t("Kelmaganlar")} value={`${data.noShowRate}%`} hint={t("{0} ta qabul", { 0: data.byStatus.NO_SHOW })} />
            <Kpi label={t("Yangi bemorlar")} value={data.newPatients} />
            <Kpi label={t("Tushum")} value={Number(data.revenue) ? formatMoney(data.revenue) : t("0 so'm")} hint={t("O'tkazilgan qabullar")} wide />
          </dl>

          <section className="panel">
            <h2 className="h3">{t("Kunlik qabullar")}</h2>
            <DailyChart daily={data.daily} />
          </section>

          <div className="stats-grid">
            <section className="panel">
              <h2 className="h3">{t("Eng band shifokorlar")}</h2>
              {data.topDoctors.length === 0 ? (
                <p className="muted">{t("Bu davrda qabullar yo'q.")}</p>
              ) : (
                <ol className="top-list">
                  {data.topDoctors.map((d) => (
                    <li key={d.doctorId}>
                      <div className="grow">
                        <strong>{d.fullName}</strong>
                        <div className="muted small">
                          {t(d.specialty)}
                          {d.averageRating != null && <>{t(", reyting {0}", { 0: d.averageRating.toFixed(1) })}</>}
                        </div>
                      </div>
                      <div className="top-num">
                        <strong>{d.appointments}</strong>
                        <span className="muted small">{t("{0} ta o'tkazildi", { 0: d.completed })}</span>
                      </div>
                    </li>
                  ))}
                </ol>
              )}
            </section>

            <section className="panel">
              <h2 className="h3">{t("Mutaxassisliklar bo'yicha")}</h2>
              <HBars rows={data.bySpecialty.map((s) => ({ label: td(s.name), value: s.appointments }))} />

              <h2 className="h3 stats-sub">{t("Holatlar bo'yicha")}</h2>
              <HBars rows={Object.entries(data.byStatus).map(([k, v]) => ({ label: STATUS[k]?.label ?? k, value: v, tone: STATUS[k]?.tone }))} />
            </section>
          </div>
        </div>
      )}
    </div>
  )
}

function Kpi({ label, value, hint, wide }) {
  return (
    <div className={`kpi${wide ? ' kpi-wide' : ''}`}>
      <dt>{label}</dt>
      <dd>
        <span className="kpi-value">{value}</span>
        {hint && <span className="kpi-hint">{hint}</span>}
      </dd>
    </div>
  )
}

/** Oddiy ustunli grafik: kutubxonasiz, faqat CSS. Har bir ustunning title'ida aniq qiymat. */
function DailyChart({ daily }) {
  const max = Math.max(1, ...daily.map((d) => d.count))
  const total = daily.reduce((s, d) => s + d.count, 0)
  if (total === 0) return <p className="muted">{t("Bu davrda qabullar yo'q.")}</p>
  const labelEvery = Math.ceil(daily.length / 8)

  return (
    <div className="chart">
      <div className="chart-max muted small">{max}</div>
      <div className="chart-bars" role="img" aria-label={t("Kunlik qabullar, eng ko'pi {0} ta", { 0: max })}>
        {daily.map((d) => (
          <div key={d.date} className="chart-col" title={t("{0}: {1} ta", { 0: formatDayMonth(d.date), 1: d.count })}>
            <div className="chart-bar" style={{ height: `${(d.count / max) * 100}%` }} />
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

function HBars({ rows }) {
  const max = Math.max(1, ...rows.map((r) => r.value))
  if (rows.length === 0) return <p className="muted">{t("Ma'lumot yo'q.")}</p>
  return (
    <ul className="hbars">
      {rows.map((r) => (
        <li key={r.label}>
          <span className="hbar-label">{r.label}</span>
          <span className="hbar-track">
            <span className={`hbar-fill${r.tone ? ` hbar-${r.tone}` : ''}`} style={{ width: `${(r.value / max) * 100}%` }} />
          </span>
          <span className="hbar-value">{r.value}</span>
        </li>
      ))}
    </ul>
  )
}
