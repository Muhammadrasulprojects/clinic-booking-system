import { useState } from 'react'
import { packageApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import Loading from '../../components/Loading.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import { PatientPicker } from './NewAppointmentDialog.jsx'
import { MANUAL_METHODS, formatDate, formatSum } from '../../utils/format.js'
import { Link } from 'react-router-dom'
import { t } from '../../i18n/index.js'

const STATUS = {
  ACTIVE: [t("Amalda"), 'confirmed'], EXPIRED: [t("Muddati o'tgan"), 'muted'], USED_UP: [t("Tugagan"), 'muted'], REFUNDED: [t("Qaytarilgan"), 'muted'],
}

/** Xizmat paketini sotish: bemorni tanlang, paketni tanlang, to'lovni qabul qiling. */
export default function PackagesPage() {
  const [patient, setPatient] = useState(null)
  const { data: catalog, loading } = useLoad(() => packageApi.catalog(), [])
  const { data: owned, reload } = useLoad(() => (patient ? packageApi.ofPatient(patient.id) : Promise.resolve(null)), [patient?.id])
  const [method, setMethod] = useState('CASH')
  const [message, setMessage] = useState(null)
  const [busy, setBusy] = useState(false)
  const [refunding, setRefunding] = useState(null)

  const sell = async (pack) => {
    setBusy(true)
    setMessage(null)
    try {
      await packageApi.sell({ packageId: pack.id, patientId: patient.id, familyMemberId: null, method })
      setMessage({ tone: 'success', text: t("\"{0}\" sotildi: {1}", { 0: pack.name, 1: formatSum(pack.price) }) })
      reload()
    } catch (e) {
      setMessage({ tone: 'error', text: e.message })
    } finally {
      setBusy(false)
    }
  }

  const refund = async () => {
    try {
      const r = await packageApi.refund(refunding.id, t("Bemor so'rovi bilan qaytarildi"))
      setMessage({ tone: 'success', text: t("{0} qaytarilishi kerak (kassadan chiqim yozildi)", { 0: formatSum(r.refunded) }) })
      reload()
    } catch (e) {
      setMessage({ tone: 'error', text: e.message })
    } finally {
      setRefunding(null)
    }
  }

  return (
    <div className="container page narrow">
      <h1>{t("Xizmat paketlari")}</h1>
      <p className="muted measure">
        {t("Paket: bir nechta xizmat oldindan arzonroq narxda to'lanadi. Keyingi qabullarda hisob ochilganda \"Paketdan yozish\" tugmasi chiqadi. Pul qabul qilish uchun")}{' '}<Link to="/reception/cash">{t("smena ochiq")}</Link>{' '}{t("bo'lishi kerak.")}
      </p>
      <section className="panel">
        <h2 className="h3">{t("1. Bemor")}</h2>
        {patient ? (
          <p><strong>{patient.fullName}</strong> <span className="muted">{patient.phone}</span>{' '}
            <button type="button" className="btn btn-ghost btn-sm" onClick={() => setPatient(null)}>{t("Boshqa bemor")}</button></p>
        ) : (
          <PatientPicker onPick={setPatient} />
        )}
      </section>

      {patient && (
        <>
          {message && <Alert tone={message.tone} onClose={() => setMessage(null)}>{message.text}</Alert>}
          <section className="panel">
            <h2 className="h3">{t("2. Paketni tanlang")}</h2>
            <Field label={t("To'lov turi")} name="method" as="select" value={method} onChange={(e) => setMethod(e.target.value)}>
              {MANUAL_METHODS.map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </Field>
            {loading ? <Loading /> : catalog?.length === 0 ? <p className="muted">{t("Faol paket yo'q. Administrator \"Paket va promo-kodlar\" bo'limida yaratadi.")}</p> : (
              <ul className="plain-list">
                {catalog?.map((p) => (
                  <li key={p.id} className="plain-row">
                    <span className="grow">
                      <strong>{p.name}</strong>
                      <br /><span className="muted small">{t("{0} · {1} kun", { 0: p.items.map((i) => `${i.serviceName} × ${i.quantity}`).join(', '), 1: p.validDays })}</span>
                    </span>
                    <span className="amount">
                      <strong>{formatSum(p.price)}</strong>
                      {Number(p.regularPrice) > Number(p.price) && <span className="muted small">{' '}{t("(alohida {0})", { 0: formatSum(p.regularPrice) })}</span>}
                    </span>
                    <button type="button" className="btn btn-primary btn-sm" disabled={busy} onClick={() => sell(p)}>{t("Sotish")}</button>
                  </li>
                ))}
              </ul>
            )}
          </section>
          <section className="panel">
            <h2 className="h3">{t("Bemorning paketlari")}</h2>
            {owned?.length === 0 && <p className="muted">{t("Paketi yo'q.")}</p>}
            <ul className="plain-list">
              {owned?.map((p) => {
                const [label, tone] = STATUS[p.status] ?? [p.status, 'muted']
                return (
                  <li key={p.id} className="plain-row">
                    <span className="grow">
                      <strong>{p.name}</strong> {p.personName && <span className="muted">· {p.personName}</span>}
                      <br /><span className="muted small">{t("{0} · {1} gacha", { 0: p.items.map((i) => `${i.serviceName}: ${i.total - i.used}/${i.total}`).join(' · '), 1: formatDate(p.expiresOn) })}</span>
                    </span>
                    <span className={`badge badge-${tone}`}>{label}</span>
                    {p.status === 'ACTIVE' && (
                      <button type="button" className="btn btn-ghost btn-sm" onClick={() => setRefunding(p)}>{t("Qaytarish")}</button>
                    )}
                  </li>
                )
              })}
            </ul>
          </section>
        </>
      )}
      {refunding && (
        <ConfirmDialog title={t("Paketni qaytarish")} confirmText={t("Qaytarish")} danger onClose={() => setRefunding(null)} onConfirm={refund}>
          {t("Ishlatilmagan xizmatlar ulushi qaytariladi. Pul kassadan beriladi.")}
        </ConfirmDialog>
      )}
    </div>
  )
}
