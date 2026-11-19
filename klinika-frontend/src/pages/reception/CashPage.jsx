import { useState } from 'react'
import { receptionApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Field from '../../components/Field.jsx'
import Kpi from '../../components/Kpi.jsx'
import ShiftBar from '../../components/ShiftBar.jsx'
import { INVOICE_STATUS, PAYMENT_METHODS, formatDateTime, formatLongDate, formatSum, formatTime, toISODate } from '../../utils/format.js'

/** Kassa: kunlik tushum va qarzdorlar. Hisob ochish va to'lov qabul qilish "Registratura" sahifasida, qabul qatorida. */
export default function CashPage() {
  const today = toISODate(new Date())
  const [date, setDate] = useState(today)
  const [tab, setTab] = useState('cash')

  return (
    <div className="container page">
      <div className="page-head">
        <h1>Kassa</h1>
      </div>
      <ShiftBar />
      <div className="tabs" role="tablist">
        <button type="button" role="tab" aria-selected={tab === 'cash'} className={`tab${tab === 'cash' ? ' is-active' : ''}`}
          onClick={() => setTab('cash')}>Kunlik kassa</button>
        <button type="button" role="tab" aria-selected={tab === 'debts'} className={`tab${tab === 'debts' ? ' is-active' : ''}`}
          onClick={() => setTab('debts')}>Qarzdorlar</button>
      </div>
      {tab === 'cash' ? <Daily date={date} setDate={setDate} today={today} /> : <Debts />}
    </div>
  )
}

function Daily({ date, setDate, today }) {
  const { data, error, loading } = useLoad(() => receptionApi.cash(date), [date])

  return (
    <>
      <div className="filters">
        <Field label="Sana" name="date" type="date" value={date} max={today}
          onChange={(e) => e.target.value && setDate(e.target.value)} />
        {date !== today && (
          <button type="button" className="btn btn-ghost filters-reset" onClick={() => setDate(today)}>Bugunga qaytish</button>
        )}
      </div>
      <p className="muted">{formatLongDate(date)}</p>
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : data && (
        <div className={loading ? 'is-refreshing' : ''}>
          <dl className="kpis">
            <Kpi label="Jami tushum" value={formatSum(data.total)} wide />
            <Kpi label="Naqd" value={formatSum(data.byMethod.CASH)} />
            <Kpi label="Karta" value={formatSum(data.byMethod.CARD)} />
            <Kpi label="O'tkazma" value={formatSum(data.byMethod.TRANSFER)} />
          </dl>

          {data.byCashier.length > 1 && (
            <p className="muted">
              Kassirlar bo'yicha: {data.byCashier.map((c) => `${c.name}: ${formatSum(c.total)}`).join(', ')}
            </p>
          )}

          {data.payments.length === 0 ? (
            <EmptyState title="Bu kunda to'lovlar yo'q" />
          ) : (
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr><th>Vaqt</th><th>Bemor</th><th>Turi</th><th>Kassir</th><th className="num">Summa</th></tr>
                </thead>
                <tbody>
                  {data.payments.map((p) => (
                    <tr key={p.id}>
                      <td>{formatTime(p.paidAt)}</td>
                      <td>{p.patientName}</td>
                      <td>
                        {PAYMENT_METHODS[p.method]}
                        {Number(p.amount) < 0 && <span className="badge badge-danger refund-badge">Qaytarish</span>}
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
  const { data, error, loading } = useLoad(() => receptionApi.debts(), [])
  const total = (data ?? []).reduce((s, i) => s + Number(i.debt), 0)

  return (
    <>
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : data?.length === 0 ? (
        <EmptyState title="Qarzdorlar yo'q">Barcha hisoblar to'langan.</EmptyState>
      ) : data && (
        <>
          <p className="muted">{data.length} ta hisob, jami qarz: <strong>{formatSum(total)}</strong>. To'lov qabul qilish uchun "Registratura"da shu kunning qabulini oching.</p>
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr><th>Qabul</th><th>Bemor</th><th>Holat</th><th className="num">Qarz</th></tr>
              </thead>
              <tbody>
                {data.map((i) => {
                  const st = INVOICE_STATUS[i.status]
                  return (
                    <tr key={i.id}>
                      <td>{formatDateTime(i.appointmentAt)}<div className="muted small">{i.doctorName}, {i.description}</div></td>
                      <td>{i.patientName}{i.accountName && i.accountName !== i.patientName && <div className="muted small">Akkaunt: {i.accountName}</div>}</td>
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
