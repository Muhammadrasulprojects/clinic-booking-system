import { useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import { STATUS, addDays, formatDayMonth, formatMoney, toISODate } from '../../utils/format.js'

const PERIODS = [
  { days: 7, label: '7 kun' },
  { days: 30, label: '30 kun' },
  { days: 90, label: '90 kun' },
]

export default function AdminStatsPage() {
  const [days, setDays] = useState(30)
  const to = toISODate(new Date())
  const from = toISODate(addDays(new Date(), -(days - 1)))
  const { data, error, loading } = useLoad(() => adminApi.stats(from, to), [from, to])

  return (
    <div className="container page">
      <div className="page-head">
        <h1>Statistika</h1>
        <div className="tabs tabs-flat" role="tablist" aria-label="Davr">
          {PERIODS.map((p) => (
            <button key={p.days} type="button" role="tab" aria-selected={days === p.days}
              className={`tab${days === p.days ? ' is-active' : ''}`} onClick={() => setDays(p.days)}>
              {p.label}
            </button>
          ))}
        </div>
      </div>

      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : data && (
        <div className={`stats${loading ? ' is-refreshing' : ''}`}>
          <p className="muted">
            {formatDayMonth(data.from)} – {formatDayMonth(data.to)}. Qabul belgilangan sana bo'yicha hisoblanadi.
          </p>

          <dl className="kpis">
            <Kpi label="Jami qabullar" value={data.totalAppointments} />
            <Kpi label="O'tkazildi" value={data.byStatus.COMPLETED} />
            <Kpi label="Bekor qilish" value={`${data.cancellationRate}%`} hint={`${data.byStatus.CANCELLED} ta qabul`} />
            <Kpi label="Kelmaganlar" value={`${data.noShowRate}%`} hint={`${data.byStatus.NO_SHOW} ta qabul`} />
            <Kpi label="Yangi bemorlar" value={data.newPatients} />
            <Kpi label="Tushum" value={Number(data.revenue) ? formatMoney(data.revenue) : "0 so'm"} hint="O'tkazilgan qabullar" wide />
          </dl>

          <section className="panel">
            <h2 className="h3">Kunlik qabullar</h2>
            <DailyChart daily={data.daily} />
          </section>

          <div className="stats-grid">
            <section className="panel">
              <h2 className="h3">Eng band shifokorlar</h2>
              {data.topDoctors.length === 0 ? (
                <p className="muted">Bu davrda qabullar yo'q.</p>
              ) : (
                <ol className="top-list">
                  {data.topDoctors.map((d) => (
                    <li key={d.doctorId}>
                      <div className="grow">
                        <strong>{d.fullName}</strong>
                        <div className="muted small">
                          {d.specialty}
                          {d.averageRating != null && <>, reyting {d.averageRating.toFixed(1)}</>}
                        </div>
                      </div>
                      <div className="top-num">
                        <strong>{d.appointments}</strong>
                        <span className="muted small">{d.completed} ta o'tkazildi</span>
                      </div>
                    </li>
                  ))}
                </ol>
              )}
            </section>

            <section className="panel">
              <h2 className="h3">Mutaxassisliklar bo'yicha</h2>
              <HBars rows={data.bySpecialty.map((s) => ({ label: s.name, value: s.appointments }))} />

              <h2 className="h3 stats-sub">Holatlar bo'yicha</h2>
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
  if (total === 0) return <p className="muted">Bu davrda qabullar yo'q.</p>
  const labelEvery = Math.ceil(daily.length / 8)

  return (
    <div className="chart">
      <div className="chart-max muted small">{max}</div>
      <div className="chart-bars" role="img" aria-label={`Kunlik qabullar, eng ko'pi ${max} ta`}>
        {daily.map((d) => (
          <div key={d.date} className="chart-col" title={`${formatDayMonth(d.date)}: ${d.count} ta`}>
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
  if (rows.length === 0) return <p className="muted">Ma'lumot yo'q.</p>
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
