import { useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useReportDemo } from '../../utils/reportWorld.js'
import WorldSwitch from '../../components/WorldSwitch.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import FinanceTabs from '../../components/FinanceTabs.jsx'
import Kpi from '../../components/Kpi.jsx'
import PeriodFilter from '../../components/PeriodFilter.jsx'
import BarChart from '../../components/BarChart.jsx'
import { PAYMENT_METHODS, formatSum, monthStart, toISODate } from '../../utils/format.js'
import { t, td } from '../../i18n/index.js'

const EXPORTS = [
  { type: 'daily', label: t("Kunlik tushum") },
  { type: 'doctors', label: t("Shifokorlar") },
  { type: 'services', label: t("Xizmatlar") },
  { type: 'payments', label: t("Barcha to'lovlar") },
]

/** Admin hisoboti: pul, qabullar, bemorlar. Jadvallarni chiroyli Excel (.xlsx) fayli qilib yuklab olish mumkin. */
export default function AdminReportsPage() {
  const [from, setFrom] = useState(monthStart())
  const [to, setTo] = useState(toISODate(new Date()))
  const [exportError, setExportError] = useState(null)
  const [demo] = useReportDemo()
  const { data, error, loading } = useLoad(() => adminApi.report(from, to), [from, to, demo], `admin:report:${demo}`)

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
        <h1>{t("Hisobotlar")}</h1>
      </div>
      <WorldSwitch />
      <PeriodFilter from={from} to={to} onChange={(f, until) => { setFrom(f); setTo(until) }} />
      <Alert>{error?.message}</Alert>
      <Alert onClose={() => setExportError(null)}>{exportError}</Alert>

      {loading && !data ? <Loading /> : data && (
        <div className={`stats${loading ? ' is-refreshing' : ''}`}>
          <dl className="kpis">
            <Kpi label={t("Tushum")} value={formatSum(data.revenue)} hint={t("Qabul qilingan to'lovlar")} wide />
            <Kpi label={t("Hisob qilingan")} value={formatSum(data.billed)} hint={t("Chegirma: {0}", { 0: formatSum(data.discounts) })} />
            <Kpi label={t("Umumiy qarz")} value={formatSum(data.outstandingDebt)} hint={t("Hozirgi holat")} />
            <Kpi label={t("Qabullar")} value={data.appointments.total} hint={t("{0} ta o'tkazildi", { 0: data.appointments.completed })} />
            <Kpi label={t("Kelmaganlar")} value={`${data.appointments.noShowPercent}%`} hint={t("{0} ta qabul", { 0: data.appointments.noShow })} />
            <Kpi label={t("Bemorlar")} value={data.patients.active} hint={t("{0} yangi, {1} qaytgan", { 0: data.patients.newPatients, 1: data.patients.returning })} />
          </dl>

          <section className="panel">
            <h2 className="h3">{t("Kunlik tushum")}</h2>
            <BarChart rows={data.daily.map((d) => ({ date: d.date, amount: d.amount }))} />
            <p className="muted small">
              {Object.entries(data.revenueByMethod).map(([k, v]) => `${PAYMENT_METHODS[k]}: ${formatSum(v)}`).join(' · ')}
            </p>
          </section>

          <section className="panel">
            <h2 className="h3">{t("Shifokorlar")}</h2>
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr><th>{t("Shifokor")}</th><th className="num">{t("Qabullar")}</th><th className="num">{t("O'tkazildi")}</th><th className="num">{t("Kelmadi")}</th><th className="num">{t("Tushum")}</th></tr>
                </thead>
                <tbody>
                  {data.doctors.map((d) => (
                    <tr key={d.doctorId}>
                      <td>{d.doctorName}<div className="muted small">{t(d.specialty)}</div></td>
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
            <h2 className="h3">{t("Eng ko'p so'raladigan xizmatlar")}</h2>
            {data.services.length === 0 ? <p className="muted">{t("Bu davrda qabullar yo'q.")}</p> : (
              <div className="table-wrap">
                <table className="table">
                  <thead><tr><th>{t("Xizmat")}</th><th className="num">{t("Qabullar")}</th><th className="num">{t("Hisob summasi")}</th></tr></thead>
                  <tbody>
                    {data.services.map((s) => (
                      <tr key={s.name}><td>{td(s.name)}</td><td className="num">{s.count}</td><td className="num">{formatSum(s.billed)}</td></tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          <section className="panel">
            <h2 className="h3">{t("Excel uchun yuklab olish")}</h2>
            <div className="head-actions">
              {EXPORTS.map((x) => (
                <button key={x.type} type="button" className="btn btn-ghost btn-sm" onClick={() => exportCsv(x.type)}>
                  {t("{0} (Excel)", { 0: x.label })}
                </button>
              ))}
            </div>
          </section>
        </div>
      )}
    </div>
  )
}
