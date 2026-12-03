import { useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useReportDemo } from '../../utils/reportWorld.js'
import WorldSwitch from '../../components/WorldSwitch.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import FinanceTabs from '../../components/FinanceTabs.jsx'
import PeriodFilter from '../../components/PeriodFilter.jsx'
import NpsPanel from '../../components/NpsPanel.jsx'
import { addDays, toISODate } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/** Qabuldan keyin bemorlar bergan baholar (NPS). Izohlarda bemor ismi ko'rsatilmaydi. */
export default function AdminNpsPage() {
  const [from, setFrom] = useState(toISODate(addDays(new Date(), -29)))
  const [to, setTo] = useState(toISODate(new Date()))
  const [demo] = useReportDemo()
  const { data, error, loading } = useLoad(() => adminApi.nps(from, to), [from, to, demo], `admin:nps:${demo}`)

  return (
    <div className="container page">
      <FinanceTabs />
      <div className="page-head"><h1>{t("Bemor baholari")}</h1></div>
      <p className="muted measure">
        {t("\"Klinikamizni do'stlaringizga tavsiya qilarmidingiz?\" savoliga 0–10 baho. NPS = tavsiya qiluvchilar (9–10) ulushi minus norozilar (0–6) ulushi. Bu — shifokor reytingidagi yulduzchalardan alohida, ichki ko'rsatkich.")}
      </p>
      <WorldSwitch />
      <PeriodFilter from={from} to={to} onChange={(f, until) => { setFrom(f); setTo(until) }} />
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : data && (
        <div className={loading ? 'is-refreshing' : ''}><NpsPanel data={data} showDoctors /></div>
      )}
    </div>
  )
}
