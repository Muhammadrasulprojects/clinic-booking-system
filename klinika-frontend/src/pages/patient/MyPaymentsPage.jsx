import { useState } from 'react'
import { appointmentApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Modal from '../../components/Modal.jsx'
import Kpi from '../../components/Kpi.jsx'
import RecordsTabs from '../../components/RecordsTabs.jsx'
import { INVOICE_STATUS, PAYMENT_METHODS, formatDate, formatSum, formatTime } from '../../utils/format.js'
import { t, td } from '../../i18n/index.js'

const FILTERS = [
  { key: 'all', label: () => t("Barchasi"), test: () => true },
  { key: 'debt', label: () => t("Qarzdor"), test: (i) => Number(i.debt) > 0 && i.status !== 'CANCELLED' },
  { key: 'paid', label: () => t("To'langan"), test: (i) => i.status === 'PAID' },
]

/**
 * Bemorning hisob-fakturalari (16.11): har bir qabul hisobi, to'langan va qolgan summa, qarzdorlik.
 * Bosilganda: hisob tafsiloti, to'lovlar tarixi (usul, sana, qaytarishlar) va kvitansiya PDF.
 * Oila a'zolarining qabullari ham shu yerda (akkaunt egasi to'laydi).
 */
export default function MyPaymentsPage() {
  const { data, error, loading } = useLoad(() => appointmentApi.invoices(), [], 'my:invoices')
  const [filter, setFilter] = useState('all')
  const [openId, setOpenId] = useState(null)
  const list = data ?? []
  const active = list.filter((i) => i.status !== 'CANCELLED')
  const paid = active.reduce((sum, i) => sum + Number(i.paid || 0), 0)
  const debt = active.reduce((sum, i) => sum + Math.max(Number(i.debt || 0), 0), 0)
  const current = FILTERS.find((f) => f.key === filter)
  const shown = list.filter(current.test)

  return (
    <div className="container page narrow">
      <RecordsTabs />
      <div className="page-head"><h1>{t("Hisob-fakturalar")}</h1></div>
      <p className="muted measure">
        {t("Qabullaringiz bo'yicha hisoblar va to'lovlar. Hisobni bossangiz, to'lovlar tarixi va kvitansiya chiqadi.")}
      </p>
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : list.length === 0 ? (
        <EmptyState title={t("Hisoblar yo'q")}>{t("Qabulga kelganingizda kassada hisob ochiladi va u shu yerda paydo bo'ladi.")}</EmptyState>
      ) : (
        <>
          <dl className="kpis">
            <Kpi label={t("Jami to'langan")} value={formatSum(paid)} />
            <Kpi label={t("Qarz")} value={formatSum(debt)} hint={debt > 0 ? t("Klinika kassasida to'lash mumkin") : t("Qarz yo'q")} />
            <Kpi label={t("Hisoblar")} value={active.length} />
          </dl>
          <div className="tabs" role="tablist" aria-label={t("Hisoblar filtri")}>
            {FILTERS.map((f) => (
              <button key={f.key} type="button" role="tab" aria-selected={filter === f.key}
                className={`tab${filter === f.key ? ' is-active' : ''}`} onClick={() => setFilter(f.key)}>
                {f.label()}<span className="tab-count">{list.filter(f.test).length}</span>
              </button>
            ))}
          </div>
          {shown.length === 0 ? <EmptyState title={t("Hech narsa topilmadi")} /> : (
            <ul className="invoice-cards">
              {shown.map((i) => {
                const st = INVOICE_STATUS[i.status] ?? INVOICE_STATUS.UNPAID
                const percent = Number(i.payable) > 0 ? Math.min(100, (Number(i.paid) / Number(i.payable)) * 100) : 100
                return (
                  <li key={i.id}>
                    <button type="button" className={`invoice-card is-${i.status.toLowerCase()}`} onClick={() => setOpenId(i.id)}>
                      <span className="invoice-card-top">
                        <strong>{td(i.description)}</strong>
                        <span className={`badge badge-${st.tone}`}>{st.label}</span>
                      </span>
                      <span className="muted small">№ {i.id} · {formatDate(i.appointmentAt)} · {i.doctorName}{i.patientName !== i.accountName ? ` · ${i.patientName}` : ''}</span>
                      <span className="invoice-card-sums">
                        <span>{formatSum(i.payable)}</span>
                        {Number(i.debt) > 0 && i.status !== 'CANCELLED' && <span className="invoice-debt">{t("Qoldiq")}: {formatSum(i.debt)}</span>}
                      </span>
                      {i.status !== 'CANCELLED' && <span className="invoice-bar" aria-hidden="true"><span style={{ width: `${percent}%` }} /></span>}
                    </button>
                  </li>
                )
              })}
            </ul>
          )}
        </>
      )}
      {openId && <InvoiceDetail id={openId} onClose={() => setOpenId(null)} />}
    </div>
  )
}

function InvoiceDetail({ id, onClose }) {
  const { data, error, loading } = useLoad(() => appointmentApi.invoice(id), [id])
  const [pdfError, setPdfError] = useState(null)
  const st = data && (INVOICE_STATUS[data.status] ?? INVOICE_STATUS.UNPAID)
  const download = () => {
    setPdfError(null)
    appointmentApi.receipt(id).catch((e) => setPdfError(e.message))
  }
  return (
    <Modal title={t("Hisob № {0}", { 0: id })} onClose={onClose} wide
      footer={data && data.status !== 'CANCELLED' && (
        <button type="button" className="btn btn-primary" onClick={download}>{t("Kvitansiya (PDF)")}</button>
      )}>
      <Alert>{error?.message || pdfError}</Alert>
      {loading && !data ? <Loading /> : data && (
        <div className="stack">
          <div className="invoice-detail-head">
            <div>
              <strong>{td(data.description)}</strong>
              <div className="muted small">{formatDate(data.appointmentAt)}, {formatTime(data.appointmentAt)} · {data.doctorName}</div>
              {data.patientName !== data.accountName && <div className="small">{t("Bemor")}: {data.patientName}</div>}
            </div>
            <span className={`badge badge-${st.tone}`}>{st.label}</span>
          </div>
          <dl className="invoice-sums">
            <div><dt>{t("Narxi")}</dt><dd>{formatSum(data.amount)}</dd></div>
            {Number(data.discount) > 0 && <div><dt>{t("Chegirma")}</dt><dd>− {formatSum(data.discount)}</dd></div>}
            <div className="is-total"><dt>{t("To'lanishi kerak")}</dt><dd>{formatSum(data.payable)}</dd></div>
            <div><dt>{t("To'langan")}</dt><dd>{formatSum(data.paid)}</dd></div>
            {data.status !== 'CANCELLED' && (
              <div className={Number(data.debt) > 0 ? 'is-debt' : ''}><dt>{t("Qoldiq")}</dt><dd>{formatSum(Math.max(Number(data.debt), 0))}</dd></div>
            )}
          </dl>
          <section>
            <h3 className="h3">{t("To'lovlar tarixi")}</h3>
            {!data.payments?.length ? <p className="muted">{t("Hali to'lov qilinmagan.")}</p> : (
              <ul className="payment-timeline">
                {data.payments.map((p) => {
                  const refund = Number(p.amount) < 0
                  return (
                    <li key={p.id} className={refund ? 'is-refund' : ''}>
                      <span className="payment-dot" aria-hidden="true" />
                      <div>
                        <strong>{refund ? t("Qaytarildi") : t("To'landi")}: {formatSum(Math.abs(Number(p.amount)))}</strong>
                        <div className="muted small">
                          {formatDate(p.paidAt)}, {formatTime(p.paidAt)} · {PAYMENT_METHODS[p.method] ?? p.method}
                          {p.receivedByName && ` · ${t("Kassir")}: ${p.receivedByName}`}
                        </div>
                        {p.note && <div className="small">{p.note}</div>}
                      </div>
                    </li>
                  )
                })}
              </ul>
            )}
          </section>
          {Number(data.debt) > 0 && data.status !== 'CANCELLED' && (
            <p className="muted small">{t("Qoldiqni klinika kassasida naqd yoki karta bilan to'lashingiz mumkin. To'lovdan keyin kvitansiya shu yerda yangilanadi.")}</p>
          )}
        </div>
      )}
    </Modal>
  )
}
