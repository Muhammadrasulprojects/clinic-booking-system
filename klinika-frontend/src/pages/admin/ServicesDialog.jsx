import { useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Modal from '../../components/Modal.jsx'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import Loading from '../../components/Loading.jsx'
import { formatDuration, formatMoney } from '../../utils/format.js'

const emptyForm = (slotMinutes) => ({ id: null, name: '', durationMinutes: slotMinutes, price: '' })

/** Shifokor ko'rsatadigan xizmatlar: nomi, davomiyligi, narxi. */
export default function ServicesDialog({ doctor, onClose }) {
  const { data, error, loading, reload } = useLoad(() => adminApi.services(doctor.id), [doctor.id])
  const [form, setForm] = useState(() => emptyForm(doctor.slotMinutes))
  const [formError, setFormError] = useState(null)
  const [fieldErrors, setFieldErrors] = useState({})
  const [busy, setBusy] = useState(false)

  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.value })
  const reset = () => {
    setForm(emptyForm(doctor.slotMinutes))
    setFormError(null)
    setFieldErrors({})
  }

  const save = async (e) => {
    e.preventDefault()
    setBusy(true)
    setFormError(null)
    setFieldErrors({})
    const payload = { name: form.name, durationMinutes: Number(form.durationMinutes), price: Number(form.price) }
    try {
      if (form.id) await adminApi.updateService(form.id, payload)
      else await adminApi.createService(doctor.id, payload)
      reset()
      reload()
    } catch (err) {
      setFormError(err.message)
      setFieldErrors(err.fieldErrors ?? {})
    } finally {
      setBusy(false)
    }
  }

  const toggle = async (s) => {
    setFormError(null)
    try {
      await adminApi.setServiceActive(s.id, !s.active)
      reload()
    } catch (err) {
      setFormError(err.message)
    }
  }

  return (
    <Modal title={`${doctor.fullName}: xizmatlar`} onClose={onClose}>
      <div className="stack">
        <Alert>{error?.message}</Alert>
        {loading && !data ? (
          <Loading />
        ) : (
          <ul className="plain-list service-admin-list">
            {data?.map((s) => (
              <li key={s.id} className={`plain-row${s.active ? '' : ' is-off'}`}>
                <span className="grow">
                  <strong>{s.name}</strong>
                  <span className="muted small service-meta">
                    {formatDuration(s.durationMinutes)}, {formatMoney(s.price)}
                    {!s.active && ', yashirilgan'}
                  </span>
                </span>
                <button type="button" className="btn btn-ghost btn-sm"
                  onClick={() => setForm({ id: s.id, name: s.name, durationMinutes: s.durationMinutes, price: Number(s.price) })}>
                  Tahrirlash
                </button>
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => toggle(s)}>
                  {s.active ? 'Yashirish' : "Ko'rsatish"}
                </button>
              </li>
            ))}
          </ul>
        )}

        <form className="service-form" onSubmit={save} noValidate>
          <h3 className="step-title">{form.id ? 'Xizmatni tahrirlash' : "Yangi xizmat qo'shish"}</h3>
          <Alert>{formError}</Alert>
          <div className="form-grid">
            <Field label="Nomi" name="name" placeholder="Masalan, EKG" value={form.name} onChange={onChange}
              error={fieldErrors.name} className="span-2" />
            <Field label="Davomiyligi (daqiqa)" name="durationMinutes" type="number" min={5} max={480} step={5}
              value={form.durationMinutes} onChange={onChange} error={fieldErrors.durationMinutes} />
            <Field label="Narxi (so'm)" name="price" type="number" min={0} step={1000} value={form.price}
              onChange={onChange} error={fieldErrors.price} />
          </div>
          <div className="row-actions">
            <button type="submit" className="btn btn-primary btn-sm" disabled={busy || !form.name.trim() || form.price === ''}>
              {busy ? 'Saqlanmoqda' : form.id ? 'Saqlash' : "Qo'shish"}
            </button>
            {form.id && (
              <button type="button" className="btn btn-ghost btn-sm" onClick={reset}>
                Bekor qilish
              </button>
            )}
          </div>
          <p className="muted small">
            Narx yoki davomiylik o'zgarsa, avval yozilgan qabullar eski narxda qoladi.
          </p>
        </form>
      </div>
    </Modal>
  )
}
