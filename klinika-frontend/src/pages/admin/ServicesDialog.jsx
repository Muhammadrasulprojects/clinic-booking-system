import { useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Modal from '../../components/Modal.jsx'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import Loading from '../../components/Loading.jsx'
import { formatDuration, formatMoney } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

const emptyForm = (slotMinutes) => ({ id: null, name: '', durationMinutes: slotMinutes, price: '' })

/** Shifokor ko'rsatadigan xizmatlar: nomi, davomiyligi, narxi. */
export default function ServicesDialog({ doctor, onClose }) {
  const { data, error, loading, reload } = useLoad(() => adminApi.services(doctor.id), [doctor.id])
  const { data: catalog, reload: reloadCatalog } = useLoad(() => adminApi.serviceCatalog(), [])
  const [pick, setPick] = useState('')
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

  // Katalogdagi, shu shifokorda hali faol bo'lmagan xizmatlar
  const activeCatalogIds = new Set((data ?? []).filter((s) => s.active).map((s) => s.catalogId))
  const available = (catalog ?? []).filter((c) => c.active && !activeCatalogIds.has(c.id))

  const attach = async () => {
    if (!pick) return
    setBusy(true)
    setFormError(null)
    try {
      await adminApi.attachCatalogDoctor(Number(pick), doctor.id)
      setPick('')
      reload()
      reloadCatalog()
    } catch (err) {
      setFormError(err.message)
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
    <Modal title={t("{0}: xizmatlar", { 0: doctor.fullName })} onClose={onClose}>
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
                    {!s.active && t(", yashirilgan")}
                  </span>
                </span>
                <button type="button" className="btn btn-ghost btn-sm"
                  onClick={() => setForm({ id: s.id, name: s.name, durationMinutes: s.durationMinutes, price: Number(s.price) })}>
                  {t("Tahrirlash")}
                </button>
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => toggle(s)}>
                  {s.active ? t("Yashirish") : t("Ko'rsatish")}
                </button>
              </li>
            ))}
          </ul>
        )}

        {available.length > 0 && !form.id && (
          <div className="service-form">
            <h3 className="step-title">{t("Katalogdan qo'shish")}</h3>
            <div className="inline-pick">
              <Field label={t("Xizmat")} name="pick" as="select" value={pick} onChange={(e) => setPick(e.target.value)}>
                <option value="">{t("Tanlang")}</option>
                {available.map((c) => (
                  <option key={c.id} value={c.id}>{c.name} — {formatDuration(c.durationMinutes)}, {formatMoney(c.price)}</option>
                ))}
              </Field>
              <button type="button" className="btn btn-primary btn-sm" disabled={busy || !pick} onClick={attach}>
                {t("Qo'shish")}
              </button>
            </div>
          </div>
        )}

        <form className="service-form" onSubmit={save} noValidate>
          <h3 className="step-title">{form.id ? t("Xizmatni tahrirlash") : t("Yangi xizmat yaratish")}</h3>
          <Alert>{formError}</Alert>
          <div className="form-grid">
            <Field label={t("Nomi")} name="name" placeholder={t("Masalan, EKG")} value={form.name} onChange={onChange}
              error={fieldErrors.name} className="span-2" />
            <Field label={t("Davomiyligi (daqiqa)")} name="durationMinutes" type="number" min={5} max={480} step={5}
              value={form.durationMinutes} onChange={onChange} error={fieldErrors.durationMinutes} />
            <Field label={t("Narxi (so'm)")} name="price" type="number" min={0} step={1000} value={form.price}
              onChange={onChange} error={fieldErrors.price} />
          </div>
          <div className="row-actions">
            <button type="submit" className="btn btn-primary btn-sm" disabled={busy || !form.name.trim() || form.price === ''}>
              {busy ? t("Saqlanmoqda") : form.id ? t("Saqlash") : t("Qo'shish")}
            </button>
            {form.id && (
              <button type="button" className="btn btn-ghost btn-sm" onClick={reset}>
                {t("Bekor qilish")}
              </button>
            )}
          </div>
          <p className="muted small">
            {t("Narx yoki davomiylik o'zgarsa, avval yozilgan qabullar eski narxda qoladi.")}{' '}
            {t("Yangi xizmat \"Xizmatlar\" katalogiga ham qo'shiladi: uni boshqa shifokorlarga ham ulash mumkin.")}
          </p>
        </form>
      </div>
    </Modal>
  )
}
