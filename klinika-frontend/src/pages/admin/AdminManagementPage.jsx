import { useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Alert from '../../components/Alert.jsx'
import Loading from '../../components/Loading.jsx'
import PeriodFilter from '../../components/PeriodFilter.jsx'
import { formatDate, monthStart, toISODate } from '../../utils/format.js'
import { t } from '../../i18n/index.js'
import { useReportDemo } from '../../utils/reportWorld.js'
import WorldSwitch from '../../components/WorldSwitch.jsx'
import { KpiCard, MonthChart, MoneyBlock, MarketingBlock, DoctorsTable, Heatmap } from './ManagementBlocks.jsx'

/** Rahbar hisoboti: klinika holati bir sahifada, o'tgan davr bilan taqqoslab. */
export default function AdminManagementPage() {
  const [from, setFrom] = useState(monthStart())
  const [to, setTo] = useState(toISODate(new Date()))
  const [demo] = useReportDemo()
  const { data, error, loading } = useLoad(() => adminApi.management(from, to), [from, to, demo], `admin:management:${demo}`)
  const [exportError, setExportError] = useState(null)

  const exportCsv = async () => {
    setExportError(null)
    try {
      await adminApi.exportManagement(from, to)
    } catch (e) {
      setExportError(e.message)
    }
  }

  const setPeriod = (f, until) => {
    setFrom(f)
    setTo(until)
  }
  const now = new Date()
  const prevMonthStart = toISODate(new Date(now.getFullYear(), now.getMonth() - 1, 1))
  const prevMonthEnd = toISODate(new Date(now.getFullYear(), now.getMonth(), 0))
  const yearStart = toISODate(new Date(now.getFullYear(), 0, 1))

  return (
    <div className="container page">
      <div className="page-head">
        <h1>{t("Rahbar hisoboti")}</h1>
        <button type="button" className="btn btn-ghost" onClick={exportCsv} disabled={!data}>{t("Excel'ga yuklab olish")}</button>
      </div>
      <WorldSwitch />
      <p className="muted measure">
        {t("Klinikaning asosiy ko'rsatkichlari. Har bir raqam yonida o'tgan teng davrga nisbatan o'zgarish ko'rsatilgan{0}.", { 0: data && ` (${formatDate(data.prevFrom)} – ${formatDate(data.prevTo)})` })}
      </p>
      <PeriodFilter from={from} to={to} onChange={setPeriod} />
      <div className="quick-periods mgmt-quick">
        <button type="button" className="btn btn-ghost btn-sm" onClick={() => setPeriod(prevMonthStart, prevMonthEnd)}>{t("O'tgan oy")}</button>
        <button type="button" className="btn btn-ghost btn-sm" onClick={() => setPeriod(yearStart, toISODate(now))}>{t("Shu yil")}</button>
      </div>
      <Alert>{error?.message}</Alert>
      <Alert onClose={() => setExportError(null)}>{exportError}</Alert>

      {loading && !data ? <Loading /> : data && (
        <div className={`mgmt${loading ? ' is-refreshing' : ''}`}>
          <dl className="mgmt-kpis">
            {data.kpis.map((k) => <KpiCard key={k.key} k={k} />)}
          </dl>

          <section className="panel mgmt-insights" aria-labelledby="ins-title">
            <h2 id="ins-title" className="h3">{t("Asosiy xulosalar")}</h2>
            <ul>
              {data.insights.map((line) => <li key={line}>{line}</li>)}
            </ul>
          </section>

          <section className="panel" aria-labelledby="trend-title">
            <h2 id="trend-title" className="h3">{t("12 oylik dinamika")}</h2>
            <MonthChart months={data.months} />
          </section>

          <div className="mgmt-grid">
            <MoneyBlock money={data.money} />
            <MarketingBlock m={data.marketing} />
          </div>

          <DoctorsTable rows={data.doctors} />

          <section className="panel" aria-labelledby="crm-title">
            <h2 id="crm-title" className="h3">{t("Mijozlar bilan ishlash (CRM)")}</h2>
            <dl className="dl-grid">
              <dt>{t("Aloqalar")}</dt><dd>{data.crm.contacts}</dd>
              <dt>{t("Bog'lanilgan bemorlar")}</dt><dd>{data.crm.patientsContacted}</dd>
              <dt>{t("Gaplashildi")}</dt><dd>{data.crm.reached}</dd>
              <dt>{t("Javob bermadi")}</dt><dd>{data.crm.noAnswer}</dd>
              <dt>{t("14 kunda qabulga yozildi")}</dt><dd><strong>{data.crm.bookedAfter}</strong> ({data.crm.conversionPercent}%)</dd>
            </dl>
            <p className="muted small">{t("Qanchalik ko'p bemorga qo'ng'iroq qilinsa, qaytib keladiganlar shuncha ko'payadi.")}</p>
          </section>

          <section className="panel" aria-labelledby="heat-title">
            <h2 id="heat-title" className="h3">{t("Qaysi kun va soatlarda band")}</h2>
            <p className="muted small">{t("Rang qancha to'q bo'lsa, shu vaqtda qabul shuncha ko'p. Xodimlar jadvalini shunga qarab tuzish mumkin.")}</p>
            <Heatmap cells={data.heatmap} />
          </section>
        </div>
      )}
    </div>
  )
}
