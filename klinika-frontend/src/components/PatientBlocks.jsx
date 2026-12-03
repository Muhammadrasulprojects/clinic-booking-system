import { Link } from 'react-router-dom'
import { appointmentApi } from '../api/endpoints.js'
import { useLoad } from '../hooks/useLoad.js'
import { INVOICE_STATUS, formatDateTime, formatLongDate, formatSum } from '../utils/format.js'
import { t, td } from '../i18n/index.js'

/** Bemorga: shifokor tavsiya qilgan qayta qabullar (hali yozilmaganlari). */
export function FollowUpsBlock() {
  const { data } = useLoad(() => appointmentApi.followUps(), [])
  if (!data?.length) return null
  return (
    <section className="waitlist" aria-labelledby="followups-title">
      <h2 id="followups-title" className="h3">{t('Qayta qabul tavsiyalari')}</h2>
      <p className="muted small">{t('Shifokor shu sanalarda qayta ko\'rikka kelishni tavsiya qilgan.')}</p>
      <ul className="waitlist-list">
        {data.map((f) => (
          <li key={f.id}>
            <div>
              <Link to={`/doctors/${f.doctorId}`} className="appt-title">{f.doctorName}</Link>
              <span className="muted"> · {t(f.specialtyName)} · {formatLongDate(f.dueDate)}</span>
              {f.note && <div className="muted small">{f.note}</div>}
            </div>
            <Link to={`/doctors/${f.doctorId}`} className="btn btn-primary btn-sm">{t('Yozilish')}</Link>
          </li>
        ))}
      </ul>
    </section>
  )
}

/** Bemorga: hisoblar va to'lovlar holati. */
export function InvoicesBlock() {
  const { data } = useLoad(() => appointmentApi.invoices(), [])
  if (!data?.length) return null
  return (
    <section className="panel" aria-labelledby="invoices-title">
      <h2 id="invoices-title" className="h3">{t("Hisoblar va to'lovlar")}</h2>
      <ul className="order-list">
        {data.map((i) => {
          const st = INVOICE_STATUS[i.status]
          return (
            <li key={i.id}>
              <div>
                <strong>{td(i.description)}</strong>
                <div className="muted small">{i.patientName} · {i.doctorName} · {formatDateTime(i.appointmentAt)}</div>
                <div className="small">
                  {t("To'lanishi kerak")}: {formatSum(i.payable)}
                  {Number(i.debt) > 0 && <>, {t('qoldiq')}: <strong>{formatSum(i.debt)}</strong></>}
                </div>
              </div>
              <span className="invoice-side">
                <span className={`badge badge-${st.tone}`}>{t(st.label)}</span>
                {i.status !== 'CANCELLED' && (
                  <button type="button" className="btn btn-ghost btn-sm" onClick={() => appointmentApi.receipt(i.id).catch(() => {})}>
                    {t('Chek (PDF)')}
                  </button>
                )}
              </span>
            </li>
          )
        })}
      </ul>
    </section>
  )
}
