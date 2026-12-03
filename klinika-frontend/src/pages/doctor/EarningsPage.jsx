import { useState } from 'react'
import { doctorPanelApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import Kpi from '../../components/Kpi.jsx'
import PeriodFilter from '../../components/PeriodFilter.jsx'
import BarChart from '../../components/BarChart.jsx'
import NpsPanel from '../../components/NpsPanel.jsx'
import { formatDayMonth, formatSum, monthStart, toISODate } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/** Shifokorning o'z daromadi: davrda qabul qilingan to'lovlar va uning foizi. */
export default function EarningsPage() {
  const [from, setFrom] = useState(monthStart())
  const [to, setTo] = useState(toISODate(new Date()))
  const { data, error, loading } = useLoad(() => doctorPanelApi.earnings(from, to), [from, to], 'doc:earnings')
  const nps = useLoad(() => doctorPanelApi.nps(from, to), [from, to], 'doc:nps')

  return (
    <div className="container page">
      <div className="page-head">
        <h1>{t("Daromad")}</h1>
      </div>
      <PeriodFilter from={from} to={to} onChange={(f, until) => { setFrom(f); setTo(until) }} />
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : data && (
        <div className={loading ? 'is-refreshing' : ''}>
          <dl className="kpis">
            <Kpi label={t("Sizning ulushingiz")} value={formatSum(data.salary)} hint={t("{0}% tushumdan", { 0: Number(data.commissionPercent) })} wide />
            <Kpi label={t("Tushum")} value={formatSum(data.revenue)} hint={t("Qabul qilingan to'lovlar")} />
            <Kpi label={t("O'tkazilgan qabullar")} value={data.completedVisits} />
          </dl>
          {Number(data.commissionPercent) === 0 && (
            <p className="muted">{t("Sizning foizingiz hali belgilanmagan. Uni administrator \"Ish haqi\" bo'limida kiritadi.")}</p>
          )}
          <p className="muted small">
            {t("Pul to'lov qabul qilingan kunga qarab hisoblanadi: qarz bo'lib qolgan qabul to'lov kelganda ulushga qo'shiladi.")}
          </p>
          <section className="panel">
            <h2 className="h3">{t("Kunlik tushum")}</h2>
            <BarChart rows={data.daily.length ? data.daily.map((d) => ({ date: d.date, amount: d.revenue })) : []} />
          </section>
          {data.daily.length > 0 && (
            <div className="table-wrap">
              <table className="table">
                <thead><tr><th>{t("Kun")}</th><th className="num">{t("Tushum")}</th><th className="num">{t("Ulush")}</th></tr></thead>
                <tbody>
                  {data.daily.map((d) => (
                    <tr key={d.date}>
                      <td>{formatDayMonth(d.date)}</td>
                      <td className="num">{formatSum(d.revenue)}</td>
                      <td className="num"><strong>{formatSum(d.salary)}</strong></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          <h2 className="h3 section-title">{t("Bemorlar bahosi")}</h2>
          {nps.data && <NpsPanel data={nps.data} />}
        </div>
      )}
    </div>
  )
}
