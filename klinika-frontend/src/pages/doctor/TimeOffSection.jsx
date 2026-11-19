import { useState } from 'react'
import { doctorPanelApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import { formatRange, toISODate } from '../../utils/format.js'

const emptyForm = () => ({ startDate: '', endDate: '', reason: '' })

/** Ta'til, kasallik yoki boshqa sabab bilan ishlamaydigan kunlarni bloklash. */
export default function TimeOffSection({ api = doctorPanelApi, forAdmin = false }) {
  const { data, error, reload } = useLoad(() => api.timeOff(), [])
  const [form, setForm] = useState(emptyForm)
  const [message, setMessage] = useState(null)
  const [busy, setBusy] = useState(false)
  const [conflict, setConflict] = useState(null) // serverning "N ta faol qabul bor" xabari
  const today = toISODate(new Date())

  const onChange = (e) => {
    const next = { ...form, [e.target.name]: e.target.value }
    // Bitta kun uchun: tugash sanasini avtomatik boshlanish bilan tenglaymiz
    if (e.target.name === 'startDate' && (!form.endDate || form.endDate < e.target.value)) next.endDate = e.target.value
    setForm(next)
    setMessage(null)
  }

  const send = async (cancelExisting) => {
    await api.addTimeOff({ ...form, reason: form.reason || null, cancelExisting })
    setForm(emptyForm())
    setMessage({ tone: 'success', text: `${formatRange(form.startDate, form.endDate)} bloklandi` })
    reload()
  }

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setMessage(null)
    try {
      await send(false)
    } catch (err) {
      // Shu kunlarga yozilgan bemorlar bor: shifokordan tasdiq so'raymiz
      if (err.status === 409 && err.message.includes('qabul')) setConflict(err.message)
      else setMessage({ tone: 'error', text: err.message })
    } finally {
      setBusy(false)
    }
  }

  const remove = async (id) => {
    setMessage(null)
    try {
      await api.removeTimeOff(id)
      reload()
    } catch (err) {
      setMessage({ tone: 'error', text: err.message })
    }
  }

  return (
    <section className="panel timeoff">
      <h2 className="h3">Ta'til va dam olish kunlari</h2>
      <p className="muted small">
        Bu kunlarda bemorlar {forAdmin ? 'shifokorga' : 'sizga'} yozila olmaydi. Haftalik jadval o'zgarmaydi.
      </p>

      <form className="timeoff-form" onSubmit={submit}>
        <Field label="Boshlanish" name="startDate" type="date" min={today} value={form.startDate} onChange={onChange} required />
        <Field label="Tugash" name="endDate" type="date" min={form.startDate || today} value={form.endDate} onChange={onChange} required />
        <Field label="Sabab (ixtiyoriy)" name="reason" maxLength={200} placeholder="Masalan, ta'til" value={form.reason} onChange={onChange} />
        <button type="submit" className="btn btn-primary" disabled={busy || !form.startDate || !form.endDate}>
          Bloklash
        </button>
      </form>

      {message && <Alert tone={message.tone} onClose={() => setMessage(null)}>{message.text}</Alert>}
      <Alert>{error?.message}</Alert>

      {data?.length > 0 && (
        <ul className="plain-list timeoff-list">
          {data.map((t) => (
            <li key={t.id} className="plain-row">
              <span className="grow">
                <strong>{formatRange(t.startDate, t.endDate)}</strong>
                {t.reason && <span className="muted">, {t.reason}</span>}
              </span>
              <button type="button" className="btn btn-ghost btn-sm" onClick={() => remove(t.id)}>
                Olib tashlash
              </button>
            </li>
          ))}
        </ul>
      )}

      {conflict && (
        <ConfirmDialog
          title="Bu kunlarda qabullar bor"
          confirmText="Saqlash va qabullarni bekor qilish"
          danger
          onClose={() => setConflict(null)}
          onConfirm={() => send(true)}
        >
          {conflict}. Bemorlar "Mening qabullarim" bo'limida qabul bekor qilinganini ko'radi.
        </ConfirmDialog>
      )}
    </section>
  )
}
