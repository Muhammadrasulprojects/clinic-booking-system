import { useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import PhoneField from '../../components/PhoneField.jsx'
import Modal from '../../components/Modal.jsx'
import { t } from '../../i18n/index.js'

/** Xodim akkauntini yaratish va tahrirlash formasi. */

export function StaffForm({ role, one, onClose, onSaved }) {
  const [form, setForm] = useState({ fullName: '', email: '', phone: '', password: '' })
  const [error, setError] = useState(null)
  const [fieldErrors, setFieldErrors] = useState({})
  const [busy, setBusy] = useState(false)
  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.value })

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    setFieldErrors({})
    try {
      const create = {
        LABORANT: adminApi.createLaborant,
        CASHIER: adminApi.createCashier,
        WAREHOUSE: adminApi.createWarehouse,
      }[role] ?? adminApi.createReceptionist
      onSaved(await create({ ...form, phone: form.phone.trim() === '+998' ? null : form.phone.trim() || null }))
    } catch (err) {
      setError(err.message)
      setFieldErrors(err.fieldErrors ?? {})
      setBusy(false)
    }
  }

  return (
    <Modal
      title={t("Yangi {0}", { 0: one.toLowerCase() })}
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            {t("Ortga")}
          </button>
          <button type="submit" form="staff-form" className="btn btn-primary" disabled={busy}>
            {busy ? t("Saqlanmoqda") : t("{0}ni qo'shish", { 0: one })}
          </button>
        </>
      }
    >
      <form id="staff-form" className="form-grid" onSubmit={submit} noValidate>
        <Alert>{error}</Alert>
        <Field label={t("Ism va familiya")} name="fullName" value={form.fullName} onChange={onChange} error={fieldErrors.fullName} />
        <PhoneField value={form.phone} onChange={onChange} error={fieldErrors.phone} hint={t("Ixtiyoriy")} />
        <Field label={t("Email (login)")} name="email" type="email" value={form.email} onChange={onChange} error={fieldErrors.email} />
        <Field label={t("Boshlang'ich parol")} name="password" type="text" value={form.password} onChange={onChange}
          error={fieldErrors.password} hint={t("Kamida 8 ta belgi: harf va raqam. Xodim kirgach, uni profilida almashtiradi.")} />
      </form>
    </Modal>
  )
}
