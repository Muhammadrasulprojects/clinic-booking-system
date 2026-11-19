import { useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import FinanceTabs from '../../components/FinanceTabs.jsx'
import Kpi from '../../components/Kpi.jsx'
import PeriodFilter from '../../components/PeriodFilter.jsx'
import BarChart from '../../components/BarChart.jsx'
import { PAYMENT_METHODS, formatSum, monthStart, toISODate } from '../../utils/format.js'

const EXPORTS = [
  { type: 'daily', label: 'Kunlik tushum' },
  { type: 'doctors', label: 'Shifokorlar' },
  { type: 'services', label: 'Xizmatlar' },
  { type: 'payments', label: "Barcha to'lovlar" },
]

/** Admin hisoboti: pul, qabullar, bemorlar. Jadvallarni Excel'da ochiladigan CSV qilib yuklab olish mumkin. */
export default function AdminReportsPage() {
  const [from, setFrom] = useState(monthStart())
  const [to, setTo] = useState(toISODate(new Date()))
  const [exportError, setExportError] = useState(null)
  const { data, error, loading } = useLoad(() => adminApi.report(from, to), [from, to])

  const exportCsv = async (type) => {
    setExportError(null)
    try {
      await adminApi.exportReport(type, from, to)
    } catch (err) {
      setExportError(err.message)
    }
  }

  return (
    <div className="container page">
      <FinanceTabs />
      <div className="page-head">
        <h1>Hisobotlar</h1>
      </div>
      <PeriodFilter from={from} to={to} onChange={(f, t) => { setFrom(f); setTo(t) }} />
      <Alert>{error?.message}</Alert>
      <Alert onClose={() => setExportError(null)}>{exportError}</Alert>

      {loading && !data ? <Loading /> : data && (
        <div className={`stats${loading ? ' is-refreshing' : ''}`}>
          <dl className="kpis">
            <Kpi label="Tushum" value={formatSum(data.revenue)} hint="Qabul qilingan to'lovlar" wide />
            <Kpi label="Hisob qilingan" value={formatSum(data.billed)} hint={`Chegirma: ${formatSum(data.discounts)}`} />
            <Kpi label="Umumiy qarz" value={formatSum(data.outstandingDebt)} hint="Hozirgi holat" />
            <Kpi label="Qabullar" value={data.appointments.total} hint={`${data.appointments.completed} ta o'tkazildi`} />
            <Kpi label="Kelmaganlar" value={`${data.appointments.noShowPercent}%`} hint={`${data.appointments.noShow} ta qabul`} />
            <Kpi label="Bemorlar" value={data.patients.active} hint={`${data.patients.newPatients} yangi, ${data.patients.returning} qaytgan`} />
          </dl>

          <section className="panel">
            <h2 className="h3">Kunlik tushum</h2>
            <BarChart rows={data.daily.map((d) => ({ date: d.date, amount: d.amount }))} />
            <p className="muted small">
              {Object.entries(data.revenueByMethod).map(([k, v]) => `${PAYMENT_METHODS[k]}: ${formatSum(v)}`).join(' · ')}
            </p>
          </section>

          <section className="panel">
            <h2 className="h3">Shifokorlar</h2>
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr><th>Shifokor</th><th className="num">Qabullar</th><th className="num">O'tkazildi</th><th className="num">Kelmadi</th><th className="num">Tushum</th></tr>
                </thead>
                <tbody>
                  {data.doctors.map((d) => (
                    <tr key={d.doctorId}>
                      <td>{d.doctorName}<div className="muted small">{d.specialty}</div></td>
                      <td className="num">{d.appointments}</td>
                      <td className="num">{d.completed}</td>
                      <td className="num">{d.noShow}</td>
                      <td className="num"><strong>{formatSum(d.revenue)}</strong></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>

          <section className="panel">
            <h2 className="h3">Eng ko'p so'raladigan xizmatlar</h2>
            {data.services.length === 0 ? <p className="muted">Bu davrda qabullar yo'q.</p> : (
              <div className="table-wrap">
                <table className="table">
                  <thead><tr><th>Xizmat</th><th className="num">Qabullar</th><th className="num">Hisob summasi</th></tr></thead>
                  <tbody>
                    {data.services.map((s) => (
                      <tr key={s.name}><td>{s.name}</td><td className="num">{s.count}</td><td className="num">{formatSum(s.billed)}</td></tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          <section className="panel">
            <h2 className="h3">Excel uchun yuklab olish</h2>
            <div className="head-actions">
              {EXPORTS.map((x) => (
                <button key={x.type} type="button" className="btn btn-ghost btn-sm" onClick={() => exportCsv(x.type)}>
                  {x.label} (CSV)
                </button>
              ))}
            </div>
          </section>
        </div>
      )}
    </div>
  )
}
