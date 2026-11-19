import { useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import FinanceTabs from '../../components/FinanceTabs.jsx'
import Kpi from '../../components/Kpi.jsx'
import PeriodFilter from '../../components/PeriodFilter.jsx'
import { formatSum, monthStart, toISODate } from '../../utils/format.js'

/** Shifokorlar ish haqi: davrdagi tushumdan foiz. Foizni shu yerda belgilanadi. */
export default function AdminPayrollPage() {
  const [from, setFrom] = useState(monthStart())
  const [to, setTo] = useState(toISODate(new Date()))
  const [notice, setNotice] = useState(null)
  const [actionError, setActionError] = useState(null)
  const { data, error, loading, reload } = useLoad(() => adminApi.payroll(from, to), [from, to])

  const exportCsv = async () => {
    setActionError(null)
    try {
      await adminApi.exportPayroll(from, to)
    } catch (err) {
      setActionError(err.message)
    }
  }

  return (
    <div className="container page">
      <FinanceTabs />
      <div className="page-head">
        <h1>Ish haqi</h1>
        <button type="button" className="btn btn-ghost" onClick={exportCsv}>Excel uchun yuklab olish (CSV)</button>
      </div>
      <p className="muted measure">
        Ish haqi = davrda qabul qilingan to'lovlar x foiz. Foiz shifokorning umumiy foizi yoki (belgilangan bo'lsa) xizmatning
        alohida foizi. Qaytarilgan pul ayriladi. Qarz bo'lib qolgan qabulning ulushi to'lov kelgan davrda hisoblanadi.
      </p>
      <PeriodFilter from={from} to={to} onChange={(f, t) => { setFrom(f); setTo(t) }} />
      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
      <Alert onClose={() => setActionError(null)}>{actionError}</Alert>
      <Alert>{error?.message}</Alert>

      {loading && !data ? <Loading /> : data && (
        <div className={loading ? 'is-refreshing' : ''}>
          <dl className="kpis">
            <Kpi label="Jami tushum" value={formatSum(data.totalRevenue)} />
            <Kpi label="Shifokorlarga to'lanadi" value={formatSum(data.totalSalary)} wide />
          </dl>
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr><th>Shifokor</th><th className="num">O'tkazilgan qabullar</th><th className="num">Tushum</th><th>Umumiy foiz</th><th className="num">Ish haqi</th></tr>
              </thead>
              <tbody>
                {data.rows.map((r) => (
                  <PayrollRow key={r.doctorId} row={r}
                    onSaved={(name, pct) => { setNotice(`${name}: foiz ${pct}% qilib belgilandi`); reload() }}
                    onError={setActionError} />
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
      <ServiceRates onNotice={setNotice} onError={setActionError} onSaved={reload} />
    </div>
  )
}

/** Xizmat bo'yicha alohida foiz: masalan, UZI uchun 40%, konsultatsiya uchun shifokorning umumiy foizi. */
function ServiceRates({ onNotice, onError, onSaved }) {
  const { data, error, loading, reload } = useLoad(() => adminApi.serviceRates(), [])

  return (
    <section className="panel service-rates">
      <h2 className="h3">Xizmat bo'yicha foiz</h2>
      <p className="muted small measure">
        Bo'sh qoldirilsa, shifokorning umumiy foizi qo'llanadi. Xizmatga alohida foiz qo'yilsa, shu xizmatdan tushgan pul
        uchun faqat o'sha foiz hisoblanadi.
      </p>
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : data && (
        <div className="table-wrap">
          <table className="table">
            <thead><tr><th>Shifokor</th><th>Xizmat</th><th className="num">Narx</th><th>Foiz</th></tr></thead>
            <tbody>
              {data.filter((s) => s.active).map((s) => (
                <ServiceRateRow key={s.id} rate={s}
                  onSaved={(msg) => { onNotice(msg); reload(); onSaved() }} onError={onError} />
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}

function ServiceRateRow({ rate, onSaved, onError }) {
  const initial = rate.commissionPercent == null ? '' : String(Number(rate.commissionPercent))
  const [value, setValue] = useState(initial)
  const [busy, setBusy] = useState(false)
  const changed = value !== initial
  const valid = value === '' || (Number(value) >= 0 && Number(value) <= 100)

  const save = async () => {
    setBusy(true)
    onError(null)
    try {
      await adminApi.setServiceCommission(rate.id, value === '' ? null : Number(value))
      onSaved(value === '' ? `${rate.name}: alohida foiz olib tashlandi` : `${rate.name}: foiz ${Number(value)}% qilib belgilandi`)
    } catch (err) {
      onError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <tr>
      <td>{rate.doctorName}</td>
      <td>{rate.name}</td>
      <td className="num">{formatSum(rate.price)}</td>
      <td>
        <span className="commission-edit">
          <input type="number" min="0" max="100" step="0.5" value={value} placeholder={`${Number(rate.doctorPercent)} (umumiy)`}
            aria-label={`${rate.name}: foiz`} onChange={(e) => setValue(e.target.value)} />
          <span>%</span>
          {changed && (
            <button type="button" className="btn btn-primary btn-sm" disabled={busy || !valid} onClick={save}>Saqlash</button>
          )}
        </span>
      </td>
    </tr>
  )
}

function PayrollRow({ row, onSaved, onError }) {
  const [value, setValue] = useState(String(Number(row.commissionPercent)))
  const [busy, setBusy] = useState(false)
  const changed = Number(value) !== Number(row.commissionPercent)
  const valid = value !== '' && Number(value) >= 0 && Number(value) <= 100

  const save = async () => {
    setBusy(true)
    onError(null)
    try {
      await adminApi.setCommission(row.doctorId, Number(value))
      onSaved(row.doctorName, Number(value))
    } catch (err) {
      onError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <tr>
      <td>
        {row.doctorName}
        <div className="muted small">{row.specialty}{!row.active && ', faol emas'}</div>
      </td>
      <td className="num">{row.completedVisits}</td>
      <td className="num">{formatSum(row.revenue)}</td>
      <td>
        <span className="commission-edit">
          <input type="number" min="0" max="100" step="0.5" value={value} aria-label={`${row.doctorName}: foiz`}
            onChange={(e) => setValue(e.target.value)} />
          <span>%</span>
          {changed && (
            <button type="button" className="btn btn-primary btn-sm" disabled={busy || !valid} onClick={save}>Saqlash</button>
          )}
        </span>
      </td>
      <td className="num"><strong>{formatSum(row.salary)}</strong></td>
    </tr>
  )
}
