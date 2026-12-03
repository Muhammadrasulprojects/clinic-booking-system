import { useState } from 'react'
import { doctorPanelApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import { formatRange, toISODate } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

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
    setMessage({ tone: 'success', text: t("{0} bloklandi", { 0: formatRange(form.startDate, form.endDate) }) })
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
      // 409: shu kunlarga qabullar bor (xabar tili har xil bo'lishi mumkin, shuning uchun faqat kodga qaraymiz)
      if (err.status === 409) setConflict(err.message)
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
      <h2 className="h3">{t("Ta'til va dam olish kunlari")}</h2>
      <p className="muted small">
        {forAdmin
          ? t("Bu kunlarda bemorlar shifokorga yozila olmaydi. Haftalik jadval o'zgarmaydi.")
          : t("Bu kunlarda bemorlar sizga yozila olmaydi. Haftalik jadval o'zgarmaydi.")}
      </p>

      <form className="timeoff-form" onSubmit={submit}>
        <Field label={t("Boshlanish")} name="startDate" type="date" min={today} value={form.startDate} onChange={onChange} required />
        <Field label={t("Tugash")} name="endDate" type="date" min={form.startDate || today} value={form.endDate} onChange={onChange} required />
        <Field label={t("Sabab (ixtiyoriy)")} name="reason" maxLength={200} placeholder={t("Masalan, ta'til")} value={form.reason} onChange={onChange} />
        <button type="submit" className="btn btn-primary" disabled={busy || !form.startDate || !form.endDate}>
          {t("Bloklash")}
        </button>
      </form>

      {message && <Alert tone={message.tone} onClose={() => setMessage(null)}>{message.text}</Alert>}
      <Alert>{error?.message}</Alert>

      {data?.length > 0 && (
        <ul className="plain-list timeoff-list">
          {data.map((off) => (
            <li key={off.id} className="plain-row">
              <span className="grow">
                <strong>{formatRange(off.startDate, off.endDate)}</strong>
                {off.reason && <span className="muted">, {off.reason}</span>}
              </span>
              <button type="button" className="btn btn-ghost btn-sm" onClick={() => remove(off.id)}>
                {t("Olib tashlash")}
              </button>
            </li>
          ))}
        </ul>
      )}

      {conflict && (
        <ConfirmDialog
          title={t("Bu kunlarda qabullar bor")}
          confirmText={t("Saqlash va qabullarni bekor qilish")}
          danger
          onClose={() => setConflict(null)}
          onConfirm={() => send(true)}
        >
          {t("{0}. Bemorlar \"Mening qabullarim\" bo'limida qabul bekor qilinganini ko'radi.", { 0: conflict })}
        </ConfirmDialog>
      )}
    </section>
  )
}
