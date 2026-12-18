import { useState } from 'react'
import { doctorPanelApi, specialtyApi, doctorApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Modal from '../../components/Modal.jsx'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import CertificateCard, { certState } from '../../components/CertificateCard.jsx'
import { formatDate, formatDateTime, toISODate } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

const TYPES = [
  { key: 'VISIT', label: t("Qabulda bo'lganlik haqida"), hint: t("Ish yoki o'quv joyiga: bemor shu kuni qabulda bo'lgan.") },
  { key: 'SICK_LEAVE', label: t("Kasallik varaqasi (dam olish)"), hint: t("Sana oralig'ini ko'rsating.") },
  { key: 'HEALTHY', label: t("Sog'lomligi haqida"), hint: t("Ko'rikda sog'lom deb topilgan.") },
  { key: 'CUSTOM', label: t("Boshqa ma'lumotnoma"), hint: t("Sarlavha va matnni o'zingiz yozasiz.") },
]

/** Qabul bo'yicha hujjatlar: ma'lumotnoma berish va boshqa mutaxassisga yo'llanma. */
export default function DocumentsDialog({ appointment, onClose, initialTab = 'certs' }) {
  const [tab, setTab] = useState(initialTab)
  return (
    <Modal title={t("Hujjatlar: {0}", { 0: appointment.patientName })} onClose={onClose}>
      <div className="stack">
        <div className="tabs" role="tablist">
          <button type="button" role="tab" aria-selected={tab === 'certs'} className={`tab${tab === 'certs' ? ' is-active' : ''}`} onClick={() => setTab('certs')}>{t("Ma'lumotnoma")}</button>
          <button type="button" role="tab" aria-selected={tab === 'refs'} className={`tab${tab === 'refs' ? ' is-active' : ''}`} onClick={() => setTab('refs')}>{t("Boshqa shifokorga yo'llanma")}</button>
        </div>
        {tab === 'certs' ? <Certificates appointment={appointment} /> : <Referrals appointment={appointment} />}
      </div>
    </Modal>
  )
}

function Certificates({ appointment }) {
  const today = toISODate(new Date())
  const { data, error, reload } = useLoad(() => doctorPanelApi.certificates(appointment.id), [appointment.id])
  const [form, setForm] = useState({ type: 'VISIT', title: '', note: '', validFrom: today, validTo: today, includeDiagnosis: false, lang: 'uz' })
  const [message, setMessage] = useState(null)
  const [busy, setBusy] = useState(false)
  const type = TYPES.find((x) => x.key === form.type)

  const onChange = (e) => {
    const v = e.target.type === 'checkbox' ? e.target.checked : e.target.value
    const next = { ...form, [e.target.name]: v }
    if (e.target.name === 'validFrom' && next.validTo < v) next.validTo = v
    setForm(next)
    setMessage(null)
  }

  const issue = async (e) => {
    e.preventDefault()
    setBusy(true)
    try {
      const needsDates = form.type === 'SICK_LEAVE'
      const c = await doctorPanelApi.issueCertificate(appointment.id, {
        type: form.type,
        title: form.type === 'CUSTOM' ? form.title : null,
        note: form.note || null,
        validFrom: needsDates ? form.validFrom : null,
        validTo: needsDates ? form.validTo : null,
        includeDiagnosis: form.includeDiagnosis,
        lang: form.lang,
      })
      setMessage({ tone: 'success', text: t("Ma'lumotnoma {0} tayyor", { 0: c.number }) })
      reload()
      doctorPanelApi.certificatePdf(c).catch(() => {})
    } catch (err) {
      setMessage({ tone: 'error', text: err.fieldErrors ? Object.values(err.fieldErrors)[0] : err.message })
    } finally {
      setBusy(false)
    }
  }

  const [revoking, setRevoking] = useState(null) // { id, reason }
  const [open, setOpen] = useState(null)
  const revoke = async (e) => {
    e.preventDefault()
    try {
      await doctorPanelApi.revokeCertificate(revoking.id, revoking.reason.trim())
      setRevoking(null)
      reload()
    } catch (err) {
      setMessage({ tone: 'error', text: err.message })
    }
  }

  return (
    <>
      {data?.length > 0 && (
        <ul className="plain-list">
          {data.map((c) => (
            <li key={c.id} className="plain-row">
              <button type="button" className="cert-open grow" onClick={() => setOpen(c)}>
                <strong><span className={`cert-dot is-${certState(c).toLowerCase()}`} aria-hidden="true" />{c.title}</strong>
                <span className="muted small">№ {c.number} · {formatDateTime(c.issuedAt)}</span>
              </button>
              {c.revoked && <span className="badge badge-danger">{t("Bekor qilingan")}</span>}
              <button type="button" className="btn btn-ghost btn-sm" onClick={() => doctorPanelApi.certificatePdf(c)}>PDF</button>
              {!c.revoked && <button type="button" className="btn btn-ghost btn-sm" onClick={() => setRevoking({ id: c.id, reason: '' })}>{t("Bekor qilish")}</button>}
            </li>
          ))}
        </ul>
      )}
      {open && (
        <Modal title={t("Ma'lumotnoma")} onClose={() => setOpen(null)} wide>
          <CertificateCard cert={open} showQr actions={<>
            <button type="button" className="btn btn-primary btn-sm" onClick={() => doctorPanelApi.certificatePdf(open)}>{t("PDF yuklab olish")}</button>
            <a className="btn btn-ghost btn-sm" href={`/verify/${open.token}`} target="_blank" rel="noreferrer">{t("Tekshirish sahifasi")}</a>
            {!open.revoked && <button type="button" className="btn btn-ghost btn-sm" onClick={() => { setRevoking({ id: open.id, reason: '' }); setOpen(null) }}>{t("Bekor qilish")}</button>}
          </>} />
        </Modal>
      )}
      {revoking && (
        <form className="inline-form" onSubmit={revoke}>
          <input aria-label={t("Bekor qilish sababi")} placeholder={t("Sabab, masalan: xato kiritilgan")} value={revoking.reason} maxLength={200}
            onChange={(e) => setRevoking({ ...revoking, reason: e.target.value })} required />
          <button type="submit" className="btn btn-primary btn-sm">{t("Bekor qilish")}</button>
          <button type="button" className="btn btn-ghost btn-sm" onClick={() => setRevoking(null)}>{t("Yopish")}</button>
        </form>
      )}
      <form className="stack" onSubmit={issue}>
        <h3 className="h3">{t("Yangi ma'lumotnoma")}</h3>
        <Alert>{error?.message}</Alert>
        <Field label={t("Turi")} name="type" as="select" value={form.type} onChange={onChange} hint={type.hint}>
          {TYPES.map((x) => <option key={x.key} value={x.key}>{x.label}</option>)}
        </Field>
        {form.type === 'CUSTOM' && <Field label={t("Sarlavha")} name="title" maxLength={150} value={form.title} onChange={onChange} required />}
        {form.type === 'SICK_LEAVE' && (
          <div className="grid-2">
            <Field label={t("Dan")} name="validFrom" type="date" value={form.validFrom} onChange={onChange} required />
            <Field label={t("Gacha")} name="validTo" type="date" min={form.validFrom} value={form.validTo} onChange={onChange} required />
          </div>
        )}
        <Field label={form.type === 'CUSTOM' ? t("Matn") : t("Qo'shimcha izoh (ixtiyoriy)")} name="note" as="textarea" rows={3} maxLength={1500}
          value={form.note} onChange={onChange} required={form.type === 'CUSTOM'} />
        <div className="grid-2">
          <Field label={t("Til")} name="lang" as="select" value={form.lang} onChange={onChange}>
            <option value="uz">{t("O'zbekcha")}</option><option value="ru">{t("Ruscha")}</option>
          </Field>
          <label className="checkbox">
            <input type="checkbox" name="includeDiagnosis" checked={form.includeDiagnosis} onChange={onChange} />
            {t("Tashxisni hujjatga yozish")}
          </label>
        </div>
        <p className="muted small">{t("Hujjatda QR-kod bor: tashkilot uni tekshira oladi. Tashxis sukut bo'yicha yozilmaydi.")}</p>
        {message && <Alert tone={message.tone} onClose={() => setMessage(null)}>{message.text}</Alert>}
        <div><button type="submit" className="btn btn-primary" disabled={busy}>{busy ? t("Tayyorlanmoqda") : t("Berish va PDF yuklab olish")}</button></div>
      </form>
    </>
  )
}

const REF_STATUS = { OPEN: [t("Yozilmagan"), 'pending'], BOOKED: [t("Yozilgan"), 'done'], CANCELLED: [t("Bekor qilingan"), 'muted'] }

function Referrals({ appointment }) {
  const { data, error, reload } = useLoad(() => doctorPanelApi.referrals(appointment.id), [appointment.id])
  const { data: specialties } = useLoad(() => specialtyApi.list(), [])
  const [form, setForm] = useState({ specialtyId: '', doctorId: '', reason: '', urgent: false })
  const { data: doctors } = useLoad(
    () => (form.specialtyId ? doctorApi.list({ specialtyId: form.specialtyId, size: 50 }) : Promise.resolve(null)),
    [form.specialtyId])
  const [message, setMessage] = useState(null)
  const [busy, setBusy] = useState(false)
  const doctorList = doctors?.content ?? doctors ?? []

  const onChange = (e) => {
    const v = e.target.type === 'checkbox' ? e.target.checked : e.target.value
    setForm({ ...form, [e.target.name]: v, ...(e.target.name === 'specialtyId' ? { doctorId: '' } : {}) })
    setMessage(null)
  }

  const send = async (e) => {
    e.preventDefault()
    setBusy(true)
    try {
      await doctorPanelApi.createReferral(appointment.id, {
        specialtyId: Number(form.specialtyId), doctorId: form.doctorId ? Number(form.doctorId) : null,
        reason: form.reason.trim(), urgent: form.urgent,
      })
      setForm({ specialtyId: '', doctorId: '', reason: '', urgent: false })
      setMessage({ tone: 'success', text: t("Yo'llanma berildi. Bemor ko'radi, registrator esa yozib qo'yishi mumkin.") })
      reload()
    } catch (err) {
      setMessage({ tone: 'error', text: err.fieldErrors ? Object.values(err.fieldErrors)[0] : err.message })
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      {data?.length > 0 && (
        <ul className="plain-list">
          {data.map((r) => {
            const [label, tone] = REF_STATUS[r.status] ?? [r.status, 'muted']
            return (
              <li key={r.id} className="plain-row">
                <span className="grow">
                  <strong>{t(r.specialtyName)}</strong>{r.toDoctorName && ` · ${r.toDoctorName}`}
                  {r.urgent && <span className="badge badge-danger">{t("Shoshilinch")}</span>}
                  <br /><span className="muted small">{r.reason} · {formatDate(r.createdAt)}</span>
                </span>
                <span className={`badge badge-${tone}`}>{label}</span>
                {r.status === 'OPEN' && (
                  <button type="button" className="btn btn-ghost btn-sm"
                    onClick={() => doctorPanelApi.cancelReferral(r.id).then(reload).catch((e) => setMessage({ tone: 'error', text: e.message }))}>
                    {t("Bekor qilish")}
                  </button>
                )}
              </li>
            )
          })}
        </ul>
      )}
      <form className="stack" onSubmit={send}>
        <h3 className="h3">{t("Yangi yo'llanma")}</h3>
        <Alert>{error?.message}</Alert>
        <Field label={t("Qaysi mutaxassisga")} name="specialtyId" as="select" value={form.specialtyId} onChange={onChange} required>
          <option value="">{t("Tanlang")}</option>
          {specialties?.map((s) => <option key={s.id} value={s.id}>{t(s.name)}</option>)}
        </Field>
        {form.specialtyId && (
          <Field label={t("Aniq shifokor (ixtiyoriy)")} name="doctorId" as="select" value={form.doctorId} onChange={onChange}>
            <option value="">{t("Istalgan shifokor")}</option>
            {doctorList.map((d) => <option key={d.id} value={d.id}>{d.fullName}</option>)}
          </Field>
        )}
        <Field label={t("Nima uchun")} name="reason" as="textarea" rows={2} maxLength={500} value={form.reason} onChange={onChange} required
          placeholder={t("Masalan: EKG va kardiolog ko'rigi kerak")} />
        <label className="checkbox"><input type="checkbox" name="urgent" checked={form.urgent} onChange={onChange} />{' '}{t("Shoshilinch")}</label>
        {message && <Alert tone={message.tone} onClose={() => setMessage(null)}>{message.text}</Alert>}
        <div><button type="submit" className="btn btn-primary" disabled={busy || !form.specialtyId || !form.reason.trim()}>{t("Yo'llanma berish")}</button></div>
      </form>
    </>
  )
}
