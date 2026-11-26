import { Link } from 'react-router-dom'
import { appointmentApi } from '../api/endpoints.js'
import { useLoad } from '../hooks/useLoad.js'
import { INVOICE_STATUS, ORDER_STATUS, formatDateTime, formatLongDate, formatSum } from '../utils/format.js'
import { t } from '../i18n/index.js'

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

/** Bemorga: tahlil buyurtmalari va boshqa mutaxassisga yo'llanmalar. */
export function OrdersBlock() {
  const { data } = useLoad(() => appointmentApi.orders(), [])
  if (!data?.length) return null
  return (
    <section className="record-section" aria-labelledby="orders-title">
      <h2 id="orders-title" className="h3">{t("Tahlil buyurtmalari va yo'llanmalar")}</h2>
      <ul className="order-list">
        {data.map((o) => {
          const st = ORDER_STATUS[o.status]
          return (
            <li key={o.id}>
              <div>
                <strong>{o.kind === 'LAB' ? t('Tahlil') : t("Yo'llanma")}:</strong> {o.title}
                {o.targetSpecialtyName && <span className="muted"> → {o.targetSpecialtyName}</span>}
                <div className="muted small">
                  {o.patientName} · {o.doctorName} · {formatDateTime(o.createdAt)}
                </div>
                {o.note && <div className="muted small">{o.note}</div>}
                {o.kind === 'REFERRAL' && (
                  <Link to="/doctors" className="small">{t('Mutaxassisni tanlash')}</Link>
                )}
              </div>
              {o.kind === 'LAB' && <span className={`badge badge-${st.tone}`}>{t(st.label)}</span>}
            </li>
          )
        })}
      </ul>
    </section>
  )
}

/** Bemorga: hisoblar va to'lovlar holati. */
export function InvoicesBlock() {
  const { data } = useLoad(() => appointmentApi.invoices(), [])
  if (!data?.length) return null
  return (
    <section className="record-section" aria-labelledby="invoices-title">
      <h2 id="invoices-title" className="h3">{t("Hisoblar va to'lovlar")}</h2>
      <ul className="order-list">
        {data.map((i) => {
          const st = INVOICE_STATUS[i.status]
          return (
            <li key={i.id}>
              <div>
                <strong>{i.description}</strong>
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
