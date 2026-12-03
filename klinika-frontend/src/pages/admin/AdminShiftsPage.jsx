import { useState } from 'react'
import { receptionApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import FinanceTabs from '../../components/FinanceTabs.jsx'
import PeriodFilter from '../../components/PeriodFilter.jsx'
import { addDays, formatDateTime, formatSum, toISODate } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/** Kassa smenalari: kim qachon ochgan-yopgan, kassadagi naqd mos keldimi. */
export default function AdminShiftsPage() {
  const [from, setFrom] = useState(toISODate(addDays(new Date(), -6)))
  const [to, setTo] = useState(toISODate(new Date()))
  const { data, error, loading } = useLoad(() => receptionApi.shifts(from, to), [from, to], 'admin:shifts')
  const mismatches = (data ?? []).filter((s) => s.difference != null && Number(s.difference) !== 0).length

  return (
    <div className="container page">
      <FinanceTabs />
      <div className="page-head"><h1>{t("Kassa smenalari")}</h1></div>
      <p className="muted measure">
        {t("Smena yopilganda kassir sanagan naqd pul tizim hisoblagan summa bilan solishtiriladi. Qizil farq — yetishmovchilik yoki ortiqcha.")}
      </p>
      <PeriodFilter from={from} to={to} onChange={(f, until) => { setFrom(f); setTo(until) }} />
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : data && (data.length === 0 ? (
        <EmptyState title={t("Bu davrda smenalar yo'q")} />
      ) : (
        <div className={loading ? 'is-refreshing' : ''}>
          {mismatches > 0 && <p className="muted">{t("Farq chiqqan smenalar:")}{' '}<strong>{mismatches}</strong></p>}
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>{t("Kassir")}</th><th>{t("Ochildi")}</th><th>{t("Yopildi")}</th>
                  <th className="num">{t("Boshlang'ich")}</th><th className="num">{t("Naqd")}</th><th className="num">{t("Karta + o'tkazma")}</th>
                  <th className="num">{t("Kutilgan")}</th><th className="num">{t("Sanalgan")}</th><th className="num">{t("Farq")}</th>
                </tr>
              </thead>
              <tbody>
                {data.map((s) => {
                  const diff = s.difference == null ? null : Number(s.difference)
                  return (
                    <tr key={s.id}>
                      <td>{s.cashierName}{s.note && <div className="muted small">{s.note}</div>}</td>
                      <td>{formatDateTime(s.openedAt)}</td>
                      <td>{s.closedAt ? formatDateTime(s.closedAt) : <span className="badge badge-pending">{t("Ochiq")}</span>}</td>
                      <td className="num">{formatSum(s.openingCash)}</td>
                      <td className="num">{formatSum(s.byMethod.CASH)}</td>
                      <td className="num">{formatSum(Number(s.byMethod.CARD) + Number(s.byMethod.TRANSFER))}</td>
                      <td className="num">{formatSum(s.expectedCash)}</td>
                      <td className="num">{s.countedCash == null ? '—' : formatSum(s.countedCash)}</td>
                      <td className="num">
                        {diff == null ? '—' : <strong className={diff === 0 ? '' : 'amount-neg'}>{diff > 0 ? '+' : ''}{formatSum(diff)}</strong>}
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        </div>
      ))}
    </div>
  )
}
