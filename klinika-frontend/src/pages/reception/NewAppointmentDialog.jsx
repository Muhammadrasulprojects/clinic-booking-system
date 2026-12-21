import { useEffect, useState } from 'react'
import { doctorApi, receptionApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Modal from '../../components/Modal.jsx'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import PhoneField from '../../components/PhoneField.jsx'
import { cleanName, nameError, phoneError } from '../../utils/phone.js'
import Loading from '../../components/Loading.jsx'
import SlotPicker from '../../components/SlotPicker.jsx'
import FamilyMemberDialog from '../../components/FamilyMemberDialog.jsx'
import { formatAge, formatDateTime, formatMoney, relationLabel } from '../../utils/format.js'
import { t, td } from '../../i18n/index.js'

/**
 * Registrator bemor nomidan yozadi: bemor (topish yoki yangi) -> kim uchun (o'zi yoki oila a'zosi) -> shifokor -> xizmat -> vaqt.
 * Oila a'zosi (bola, ota-ona) bemor akkauntiga shu yerning o'zida qo'shiladi.
 */
export default function NewAppointmentDialog({ doctors, initialPatient = null, initialMemberId = null, onClose, onDone }) {
  const [patient, setPatient] = useState(initialPatient)
  const [memberId, setMemberId] = useState(initialMemberId)
  const [addingMember, setAddingMember] = useState(false)
  const [doctorId, setDoctorId] = useState('')
  const [serviceId, setServiceId] = useState(null)
  const [slot, setSlot] = useState(null)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const [refresh, setRefresh] = useState(0)

  const { data: doctor, loading: doctorLoading } = useLoad(
    () => (doctorId ? doctorApi.get(doctorId) : Promise.resolve(null)),
    [doctorId],
  )
  const { data: family, reload: reloadFamily } = useLoad(
    () => (patient ? receptionApi.family(patient.id) : Promise.resolve([])), [patient?.id])
  const { data: services } = useLoad(() => (doctorId ? doctorApi.services(doctorId) : Promise.resolve([])), [doctorId])

  useEffect(() => {
    setServiceId(services?.[0]?.id ?? null)
  }, [services])

  const submit = async () => {
    setBusy(true)
    setError(null)
    try {
      onDone(await receptionApi.book({ patientId: patient.id, familyMemberId: memberId, doctorId: Number(doctorId), serviceId, startAt: slot.startAt }))
    } catch (err) {
      setError(err.message)
      setBusy(false)
      if (err.status === 409) {
        setSlot(null)
        setRefresh((r) => r + 1)
      }
    }
  }

  return (
    <Modal
      title={t("Bemorni qabulga yozish")}
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose} disabled={busy}>
            {t("Ortga")}
          </button>
          <button type="button" className="btn btn-primary" onClick={submit} disabled={!patient || !slot || busy}>
            {busy ? t("Yozilmoqda") : slot ? t("{0} ga yozish", { 0: formatDateTime(slot.startAt) }) : t("Bemor va vaqtni tanlang")}
          </button>
        </>
      }
    >
      <div className="stack">
        <Alert>{error}</Alert>

        <section className="step">
          <h3 className="step-title">{t("1. Bemor")}</h3>
          {patient ? (
            <div className="picked">
              <span>
                <strong>{patient.fullName}</strong>
                <span className="muted">{patient.phone && `, ${patient.phone}`}</span>
              </span>
              <button type="button" className="btn btn-ghost btn-sm" onClick={() => { setPatient(null); setMemberId(null) }}>
                {t("O'zgartirish")}
              </button>
            </div>
          ) : (
            <PatientPicker onPick={setPatient} />
          )}
          {patient && (
            <div className="field">
              <label htmlFor="for-whom">{t("Kim uchun")}</label>
              <div className="row-actions">
                <select id="for-whom" value={memberId ?? ''} onChange={(e) => setMemberId(e.target.value ? Number(e.target.value) : null)}>
                  <option value="">{t("Bemorning o'zi")}</option>
                  {(family ?? []).map((m) => (
                    <option key={m.id} value={m.id}>
                      {m.fullName} ({relationLabel(m.relation)}, {formatAge(m.birthDate)})
                    </option>
                  ))}
                </select>
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => setAddingMember(true)}>
                  {t("+ Oila a'zosi")}
                </button>
              </div>
              <p className="muted small">{t("Bola yoki ota-ona alohida akkaunt ochmaydi: bemor akkauntiga qo'shiladi, tibbiy kartasi alohida yuritiladi.")}</p>
            </div>
          )}
        </section>

        <section className="step">
          <h3 className="step-title">{t("2. Shifokor va xizmat")}</h3>
          <div className="form-grid">
            <Field label={t("Shifokor")} name="doctor" as="select" value={doctorId}
              onChange={(e) => { setDoctorId(e.target.value); setSlot(null) }}>
              <option value="">{t("Tanlang")}</option>
              {doctors.map((d) => (
                <option key={d.id} value={d.id}>
                  {d.fullName} ({t(d.specialty.name)})
                </option>
              ))}
            </Field>
            <Field label={t("Xizmat")} name="service" as="select" value={serviceId ?? ''} disabled={!services?.length}
              onChange={(e) => setServiceId(Number(e.target.value))}>
              {(services ?? []).map((s) => (
                <option key={s.id} value={s.id}>
                  {td(s.name)} ({formatMoney(s.price)})
                </option>
              ))}
            </Field>
          </div>
        </section>

        {doctorId && (
          <section className="step">
            <h3 className="step-title">{t("3. Vaqt")}</h3>
            {doctorLoading || !doctor ? (
              <Loading />
            ) : (
              <SlotPicker doctor={doctor} serviceId={serviceId} selected={slot} onSelect={setSlot} refreshKey={refresh} />
            )}
          </section>
        )}
      </div>
      {addingMember && (
        <FamilyMemberDialog
          member={{ fullName: '', birthDate: '', relation: 'CHILD' }}
          save={(body) => receptionApi.addFamily(patient.id, body)}
          onClose={() => setAddingMember(false)}
          onDone={(created) => {
            setAddingMember(false)
            reloadFamily()
            setMemberId(created.id)
          }}
        />
      )}
    </Modal>
  )
}

/** Mavjud bemorni qidirish yoki yangi bemor kartasini ochish. */
export function PatientPicker({ onPick }) {
  const [q, setQ] = useState('')
  const [results, setResults] = useState(null)
  const [adding, setAdding] = useState(false)
  const [form, setForm] = useState({ fullName: '', phone: '', email: '' })
  const [error, setError] = useState(null)
  const [fieldErrors, setFieldErrors] = useState({})
  const [busy, setBusy] = useState(false)

  // Yozishdan to'xtagach 300 ms o'tib qidiramiz
  useEffect(() => {
    if (q.trim().length < 2) {
      setResults(null)
      return
    }
    let cancelled = false
    const timer = setTimeout(() => {
      receptionApi.searchPatients(q.trim())
        .then((list) => !cancelled && setResults(list))
        .catch(() => !cancelled && setResults([]))
    }, 300)
    return () => {
      cancelled = true
      clearTimeout(timer)
    }
  }, [q])

  const create = async (e) => {
    e.preventDefault()
    setError(null)
    // 16.13: ism-familiya va to'g'ri telefonsiz bemor kartasi ochilmaydi
    const local = { fullName: nameError(form.fullName), phone: phoneError(form.phone) }
    if (local.fullName || local.phone) {
      setFieldErrors(local)
      return
    }
    setBusy(true)
    setFieldErrors({})
    try {
      onPick(await receptionApi.createPatient({ ...form, fullName: cleanName(form.fullName), phone: form.phone.trim(), email: form.email.trim() || null }))
    } catch (err) {
      setError(err.message)
      setFieldErrors(err.fieldErrors ?? {})
      setBusy(false)
    }
  }

  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.value })

  if (adding) {
    return (
      <form className="form-grid" onSubmit={create} noValidate>
        <Alert>{error}</Alert>
        <Field label={t("Ism va familiya")} name="fullName" value={form.fullName} onChange={onChange} error={fieldErrors.fullName} autoFocus />
        <PhoneField value={form.phone} onChange={onChange} error={fieldErrors.phone} required
          hint={t("Shu raqamli bemor bo'lsa, yangisi ochilmaydi: avval qidiruvdan toping")} />
        <Field label={t("Email (ixtiyoriy)")} name="email" type="email" value={form.email} onChange={onChange}
          error={fieldErrors.email} hint={t("Bo'lsa, tasdiq va eslatma xati yuboriladi")} className="span-2" />
        <div className="span-2 row-actions">
          <button type="submit" className="btn btn-primary btn-sm" disabled={busy}>
            {busy ? t("Saqlanmoqda") : t("Bemorni saqlash")}
          </button>
          <button type="button" className="btn btn-ghost btn-sm" onClick={() => setAdding(false)}>
            {t("Qidiruvga qaytish")}
          </button>
        </div>
      </form>
    )
  }

  return (
    <div className="stack-sm">
      <Field label={t("Ism, telefon yoki email bo'yicha qidirish")} name="patient-search" type="search" value={q}
        onChange={(e) => setQ(e.target.value)} placeholder={t("Kamida 2 ta belgi")} autoFocus />
      {results && results.length > 0 && (
        <ul className="pick-list">
          {results.map((p) => (
            <li key={p.id}>
              <button type="button" disabled={!p.enabled} onClick={() => onPick(p)}>
                <strong>{p.fullName}</strong>
                <span className="muted small">
                  {p.phone ?? t("Telefon yo'q")}
                  {!p.enabled && t(", bloklangan")}
                </span>
              </button>
            </li>
          ))}
        </ul>
      )}
      {results && results.length === 0 && <p className="muted small">{t("Bunday bemor topilmadi.")}</p>}
      <button type="button" className="btn btn-ghost btn-sm" onClick={() => { setAdding(true); setForm((f) => ({ ...f, fullName: /\d/.test(q) ? '' : q })) }}>
        {t("Yangi bemor qo'shish")}
      </button>
    </div>
  )
}
