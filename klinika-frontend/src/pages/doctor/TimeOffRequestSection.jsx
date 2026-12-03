import { useState } from 'react'
import { doctorPanelApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import { formatRange, toISODate } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

const emptyForm = () => ({ startDate: '', endDate: '', reason: '' })

/** Ta'til so'rovi: shifokor sanalarni yuboradi, administrator tasdiqlaydi. */
export default function TimeOffRequestSection({ onSent }) {
  const { data } = useLoad(() => doctorPanelApi.timeOff(), [])
  const [form, setForm] = useState(emptyForm)
  const [message, setMessage] = useState(null)
  const [busy, setBusy] = useState(false)
  const today = toISODate(new Date())

  const onChange = (e) => {
    const next = { ...form, [e.target.name]: e.target.value }
    if (e.target.name === 'startDate' && (!form.endDate || form.endDate < e.target.value)) next.endDate = e.target.value
    setForm(next)
    setMessage(null)
  }

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    try {
      await doctorPanelApi.addTimeOff({ ...form, reason: form.reason || null, cancelExisting: false })
      setForm(emptyForm())
      setMessage({ tone: 'success', text: t("So'rov administratorga yuborildi. Natija shu sahifada ko'rinadi.") })
      onSent?.()
    } catch (err) {
      setMessage({ tone: 'error', text: err.message })
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="panel timeoff">
      <h2 className="h3">{t("Ta'til yoki dam olish kunlarini so'rash")}</h2>
      <p className="muted small">
        {t("Tasdiqlangunga qadar bemorlar sizga yozilaveradi. Shu kunlarga yozilgan bemorlar bo'lsa, administrator ularni ko'radi va o'zi hal qiladi.")}
      </p>
      <form className="timeoff-form" onSubmit={submit}>
        <Field label={t("Boshlanish")} name="startDate" type="date" min={today} value={form.startDate} onChange={onChange} required />
        <Field label={t("Tugash")} name="endDate" type="date" min={form.startDate || today} value={form.endDate} onChange={onChange} required />
        <Field label={t("Sabab (ixtiyoriy)")} name="reason" maxLength={200} placeholder={t("Masalan, ta'til")} value={form.reason} onChange={onChange} />
        <button type="submit" className="btn btn-primary" disabled={busy || !form.startDate || !form.endDate}>
          {t("So'rov yuborish")}
        </button>
      </form>
      {message && <Alert tone={message.tone} onClose={() => setMessage(null)}>{message.text}</Alert>}
      {data?.length > 0 && (
        <>
          <h3 className="h4">{t("Tasdiqlangan ta'tillar")}</h3>
          <ul className="plain-list">
            {data.map((off) => (
              <li key={off.id} className="plain-row">
                <span className="grow">
                  <strong>{formatRange(off.startDate, off.endDate)}</strong>
                  {off.reason && <span className="muted">, {off.reason}</span>}
                </span>
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  )
}
