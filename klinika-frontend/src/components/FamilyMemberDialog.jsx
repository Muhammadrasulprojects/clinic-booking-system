import { useState } from 'react'
import Field from './Field.jsx'
import Alert from './Alert.jsx'
import Modal from './Modal.jsx'
import { RELATIONS, toISODate } from '../utils/format.js'
import { t } from '../i18n/index.js'

/** Oila a'zosini qo'shish yoki tahrirlash. save(body): bemorning o'zi (Profil) yoki registrator (bemor kartasi). */
export default function FamilyMemberDialog({ member, save, onClose, onDone }) {
  const [form, setForm] = useState({ fullName: member.fullName, birthDate: member.birthDate, relation: member.relation })
  const [fieldErrors, setFieldErrors] = useState({})
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.value })

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    setFieldErrors({})
    try {
      const body = { ...form, birthDate: form.birthDate || null }
      onDone(await save(body))
    } catch (err) {
      setError(err.message)
      setFieldErrors(err.fieldErrors ?? {})
      setBusy(false)
    }
  }

  return (
    <Modal
      title={member.id ? t("Oila a'zosini tahrirlash") : t("Oila a'zosini qo'shish")}
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose} disabled={busy}>
            {t('Ortga')}
          </button>
          <button type="submit" form="member-form" className="btn btn-primary" disabled={busy}>
            {busy ? t('Saqlanmoqda') : t('Saqlash')}
          </button>
        </>
      }
    >
      <form id="member-form" className="stack" onSubmit={submit} noValidate>
        <Alert>{error}</Alert>
        <Field label={t('Ism va familiya')} name="fullName" value={form.fullName} onChange={onChange} error={fieldErrors.fullName} />
        <Field label={t("Tug'ilgan sana")} name="birthDate" type="date" max={toISODate(new Date())} value={form.birthDate}
          onChange={onChange} error={fieldErrors.birthDate} />
        <div className="field">
          <label htmlFor="relation">{t('Kim')}</label>
          <select id="relation" name="relation" value={form.relation} onChange={onChange}>
            {RELATIONS.map((r) => (
              <option key={r.key} value={r.key}>{t(r.label)}</option>
            ))}
          </select>
        </div>
      </form>
    </Modal>
  )
}
