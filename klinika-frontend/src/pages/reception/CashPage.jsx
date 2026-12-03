import { useState } from 'react'
import { receptionApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useLive } from '../../hooks/useLive.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Field from '../../components/Field.jsx'
import Kpi from '../../components/Kpi.jsx'
import ShiftBar from '../../components/ShiftBar.jsx'
import { INVOICE_STATUS, PAYMENT_METHODS, formatDateTime, formatLongDate, formatSum, formatTime, toISODate } from '../../utils/format.js'
import { t, td } from '../../i18n/index.js'

/** Kassa: kunlik tushum va qarzdorlar. Hisob ochish va to'lov qabul qilish "Registratura" sahifasida, qabul qatorida. */
export default function CashPage() {
  const today = toISODate(new Date())
  const [date, setDate] = useState(today)
  const [tab, setTab] = useState('cash')

  return (
    <div className="container page">
      <div className="page-head">
        <h1>{t("Kassa")}</h1>
      </div>
      <ShiftBar />
      <div className="tabs" role="tablist">
        <button type="button" role="tab" aria-selected={tab === 'cash'} className={`tab${tab === 'cash' ? ' is-active' : ''}`}
          onClick={() => setTab('cash')}>{t("Kunlik kassa")}</button>
        <button type="button" role="tab" aria-selected={tab === 'debts'} className={`tab${tab === 'debts' ? ' is-active' : ''}`}
          onClick={() => setTab('debts')}>{t("Qarzdorlar")}</button>
      </div>
      {tab === 'cash' ? <Daily date={date} setDate={setDate} today={today} /> : <Debts />}
    </div>
  )
}

function Daily({ date, setDate, today }) {
  const { data, error, loading, reload } = useLoad(() => receptionApi.cash(date), [date], 'rec:cash')
  useLive('billing', reload)

  return (
    <>
      <div className="filters">
        <Field label={t("Sana")} name="date" type="date" value={date} max={today}
          onChange={(e) => e.target.value && setDate(e.target.value)} />
        {date !== today && (
          <button type="button" className="btn btn-ghost filters-reset" onClick={() => setDate(today)}>{t("Bugunga qaytish")}</button>
        )}
      </div>
      <p className="muted">{formatLongDate(date)}</p>
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : data && (
        <div className={loading ? 'is-refreshing' : ''}>
          <dl className="kpis">
            <Kpi label={t("Jami tushum")} value={formatSum(data.total)} wide />
            <Kpi label={t("Naqd")} value={formatSum(data.byMethod.CASH)} />
            <Kpi label={t("Karta")} value={formatSum(data.byMethod.CARD)} />
            <Kpi label={t("O'tkazma")} value={formatSum(data.byMethod.TRANSFER)} />
          </dl>

          {data.byCashier.length > 1 && (
            <p className="muted">
              {t("Kassirlar bo'yicha: {0}", { 0: data.byCashier.map((c) => `${c.name}: ${formatSum(c.total)}`).join(', ') })}
            </p>
          )}

          {data.payments.length === 0 ? (
            <EmptyState title={t("Bu kunda to'lovlar yo'q")} />
          ) : (
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr><th>{t("Vaqt")}</th><th>{t("Bemor")}</th><th>{t("Turi")}</th><th>{t("Kassir")}</th><th className="num">{t("Summa")}</th></tr>
                </thead>
                <tbody>
                  {data.payments.map((p) => (
                    <tr key={p.id}>
                      <td>{formatTime(p.paidAt)}</td>
                      <td>{p.patientName}</td>
                      <td>
                        {PAYMENT_METHODS[p.method]}
                        {Number(p.amount) < 0 && <span className="badge badge-danger refund-badge">{t("Qaytarish")}</span>}
                        {p.note && <div className="muted small">{p.note}</div>}
                      </td>
                      <td className="muted">{p.receivedByName}</td>
                      <td className="num"><strong>{formatSum(p.amount)}</strong></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </>
  )
}

function Debts() {
  const { data, error, loading, reload } = useLoad(() => receptionApi.debts(), [], 'rec:debts')
  useLive('billing', reload)
  const total = (data ?? []).reduce((s, i) => s + Number(i.debt), 0)

  return (
    <>
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : data?.length === 0 ? (
        <EmptyState title={t("Qarzdorlar yo'q")}>{t("Barcha hisoblar to'langan.")}</EmptyState>
      ) : data && (
        <>
          <p className="muted">{t("{0} ta hisob, jami qarz:", { 0: data.length })}{' '}<strong>{formatSum(total)}</strong>{t(". To'lov qabul qilish uchun \"Registratura\"da shu kunning qabulini oching.")}</p>
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr><th>{t("Qabul")}</th><th>{t("Bemor")}</th><th>{t("Holat")}</th><th className="num">{t("Qarz")}</th></tr>
              </thead>
              <tbody>
                {data.map((i) => {
                  const st = INVOICE_STATUS[i.status]
                  return (
                    <tr key={i.id}>
                      <td>{formatDateTime(i.appointmentAt)}<div className="muted small">{i.doctorName}, {td(i.description)}</div></td>
                      <td>{i.patientName}{i.accountName && i.accountName !== i.patientName && <div className="muted small">{t("Akkaunt: {0}", { 0: i.accountName })}</div>}</td>
                      <td><span className={`badge badge-${st.tone}`}>{st.label}</span></td>
                      <td className="num"><strong>{formatSum(i.debt)}</strong></td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        </>
      )}
    </>
  )
}
