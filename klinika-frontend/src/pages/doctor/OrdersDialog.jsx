import { useState } from 'react'
import { doctorPanelApi, specialtyApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Modal from '../../components/Modal.jsx'
import Field from '../../components/Field.jsx'
import Alert from '../../components/Alert.jsx'
import Loading from '../../components/Loading.jsx'
import { ORDER_STATUS, addDays, formatLongDate, toISODate } from '../../utils/format.js'

/** Qabul bo'yicha: tahlil buyurtmasi, boshqa mutaxassisga yo'llanma va qayta qabul sanasi. */
export default function OrdersDialog({ appointment, onClose }) {
  return (
    <Modal title={`Buyurtma va qayta qabul: ${appointment.patientName}`} onClose={onClose}>
      <div className="stack stack-lg">
        <OrdersSection appointment={appointment} />
        <FollowUpSection appointment={appointment} />
      </div>
    </Modal>
  )
}

function OrdersSection({ appointment }) {
  const { data: orders, error, loading, reload } = useLoad(() => doctorPanelApi.orders(appointment.id), [appointment.id])
  const { data: specialties } = useLoad(() => specialtyApi.list(), [])
  const [form, setForm] = useState({ kind: 'LAB', title: '', note: '', targetSpecialtyId: '' })
  const [formError, setFormError] = useState(null)
  const [busy, setBusy] = useState(false)
  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.value })

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setFormError(null)
    try {
      await doctorPanelApi.createOrder(appointment.id, {
        kind: form.kind,
        title: form.title,
        note: form.note || null,
        targetSpecialtyId: form.kind === 'REFERRAL' ? Number(form.targetSpecialtyId) || null : null,
      })
      setForm({ ...form, title: '', note: '' })
      reload()
    } catch (err) {
      setFormError(err.message)
    } finally {
      setBusy(false)
    }
  }

  const cancel = async (o) => {
    setFormError(null)
    try {
      await doctorPanelApi.cancelOrder(o.id)
      reload()
    } catch (err) {
      setFormError(err.message)
    }
  }

  const isLab = form.kind === 'LAB'
  return (
    <section>
      <h3 className="h4">Tahlil va yo'llanmalar</h3>
      <Alert>{error?.message}</Alert>
      {loading && !orders ? <Loading /> : orders?.length === 0 ? (
        <p className="muted">Bu qabulda buyurtmalar yo'q.</p>
      ) : (
        <ul className="order-list">
          {orders?.map((o) => {
            const st = ORDER_STATUS[o.status]
            return (
              <li key={o.id}>
                <div>
                  <strong>{o.kind === 'LAB' ? 'Tahlil' : "Yo'llanma"}:</strong> {o.title}
                  {o.targetSpecialtyName && <span className="muted"> → {o.targetSpecialtyName}</span>}
                  {o.note && <div className="muted small">{o.note}</div>}
                </div>
                <span className={`badge badge-${st.tone}`}>{st.label}</span>
                {o.status === 'ORDERED' && (
                  <button type="button" className="btn btn-ghost btn-sm" onClick={() => cancel(o)}>Bekor qilish</button>
                )}
              </li>
            )
          })}
        </ul>
      )}

      <form className="stack order-form" onSubmit={submit} noValidate>
        <Alert>{formError}</Alert>
        <Field label="Turi" name="kind" as="select" value={form.kind} onChange={onChange}>
          <option value="LAB">Tahlil buyurtmasi (laborantga)</option>
          <option value="REFERRAL">Boshqa mutaxassisga yo'llanma</option>
        </Field>
        {!isLab && (
          <Field label="Mutaxassislik" name="targetSpecialtyId" as="select" value={form.targetSpecialtyId} onChange={onChange}>
            <option value="">Tanlang</option>
            {(specialties ?? []).map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
          </Field>
        )}
        <Field label={isLab ? 'Qaysi tahlillar' : "Yo'llanma sababi"} name="title" value={form.title} maxLength={200}
          placeholder={isLab ? 'Masalan, umumiy qon tahlili, qand miqdori' : 'Masalan, ko\'z tubi tekshiruvi'}
          onChange={onChange} />
        <Field label="Izoh (ixtiyoriy)" name="note" as="textarea" rows={2} maxLength={1000} value={form.note} onChange={onChange}
          hint={isLab ? 'Masalan: och qoringa topshirilsin' : 'Bemor shu izohni ko\'radi'} />
        <div>
          <button type="submit" className="btn btn-primary btn-sm"
            disabled={busy || !form.title.trim() || (!isLab && !form.targetSpecialtyId)}>
            {busy ? 'Saqlanmoqda' : isLab ? 'Tahlil buyurtma qilish' : "Yo'llanma berish"}
          </button>
        </div>
      </form>
    </section>
  )
}

function FollowUpSection({ appointment }) {
  const { data, error, loading, reload } = useLoad(() => doctorPanelApi.followUps(), [])
  const existing = (data ?? []).find((f) => f.appointmentId === appointment.id)
  const [date, setDate] = useState('')
  const [note, setNote] = useState('')
  const [busy, setBusy] = useState(false)
  const [formError, setFormError] = useState(null)
  const today = toISODate(new Date())

  const save = async (e) => {
    e.preventDefault()
    setBusy(true)
    setFormError(null)
    try {
      await doctorPanelApi.setFollowUp(appointment.id, { dueDate: date, note: note || null })
      setDate('')
      setNote('')
      reload()
    } catch (err) {
      setFormError(err.message)
    } finally {
      setBusy(false)
    }
  }

  const remove = async () => {
    setFormError(null)
    try {
      await doctorPanelApi.removeFollowUp(appointment.id)
      reload()
    } catch (err) {
      setFormError(err.message)
    }
  }

  return (
    <section>
      <h3 className="h4">Qayta qabul</h3>
      <Alert>{error?.message}</Alert>
      <Alert>{formError}</Alert>
      {loading && !data ? <Loading /> : existing && (
        <p className="followup-current">
          Belgilangan: <strong>{formatLongDate(existing.dueDate)}</strong>
          {existing.note && <span className="muted"> ({existing.note})</span>}{' '}
          <button type="button" className="btn btn-ghost btn-sm" onClick={remove}>Olib tashlash</button>
        </p>
      )}
      <p className="muted small">
        Sanaga 2 kun qolganda bemorga email va Telegram orqali eslatma ketadi. Bemor shu vaqtgacha yozilgan bo'lsa, eslatma yuborilmaydi.
      </p>
      <form className="stack" onSubmit={save} noValidate>
        <div className="quick-periods">
          {[['1 hafta', 7], ['2 hafta', 14], ['1 oy', 30], ['3 oy', 90]].map(([label, days]) => (
            <button key={label} type="button" className="btn btn-ghost btn-sm"
              onClick={() => setDate(toISODate(addDays(new Date(), days)))}>
              {label} dan keyin
            </button>
          ))}
        </div>
        <Field label="Qayta qabul sanasi" name="dueDate" type="date" min={today} value={date} onChange={(e) => setDate(e.target.value)} />
        <Field label="Bemorga izoh (ixtiyoriy)" name="followNote" value={note} maxLength={300} onChange={(e) => setNote(e.target.value)}
          placeholder="Masalan, tahlil natijalari bilan keling" />
        <div>
          <button type="submit" className="btn btn-primary btn-sm" disabled={busy || !date}>
            {busy ? 'Saqlanmoqda' : existing ? "Sanani o'zgartirish" : 'Belgilash'}
          </button>
        </div>
      </form>
    </section>
  )
}
