import { useState } from 'react'
import { familyApi, portalApi } from '../api/endpoints.js'
import { useLoad } from '../hooks/useLoad.js'
import Modal from './Modal.jsx'
import Field from './Field.jsx'
import Alert from './Alert.jsx'
import { toISODate } from '../utils/format.js'
import { t } from '../i18n/index.js'

/**
 * Bitta PDF: sog'liq profili, tashriflar (tashxis, retsept), tahlil ko'rsatkichlari, dorilar, ma'lumotnomalar
 * va (xohlasa) yuklangan tahlil fayllari. Boshqa klinikaga yoki xorijga borganda ko'rsatish uchun.
 */
export default function MedicalSummaryDialog({ onClose }) {
  const { data: family } = useLoad(() => familyApi.list().catch(() => []), [])
  const [form, setForm] = useState({ member: '', period: 'all', from: '', to: '', attachments: true })
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.type === 'checkbox' ? e.target.checked : e.target.value })

  const range = () => {
    const today = new Date()
    if (form.period === 'year') {
      const from = new Date(today)
      from.setFullYear(today.getFullYear() - 1)
      return { from: toISODate(from), to: toISODate(today) }
    }
    if (form.period === 'custom') return { from: form.from || null, to: form.to || null }
    return { from: null, to: null }
  }

  const download = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await portalApi.medicalSummary({ familyMemberId: form.member || null, ...range(), attachments: form.attachments })
      onClose()
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal title={t("Tibbiy ko'chirma")} onClose={onClose}>
      <form className="stack" onSubmit={download} noValidate>
        <p className="muted small">
          {t("Barcha tibbiy ma'lumotingiz bitta PDF faylda: sog'liq profili, tashriflar, tashxis va retseptlar, tahlil natijalari, dorilar va ma'lumotnomalar. Boshqa klinikaga borganda shifokorga ko'rsating.")}
        </p>
        <Alert>{error}</Alert>
        {family?.length > 0 && (
          <Field label={t('Kim uchun')} name="member" as="select" value={form.member} onChange={onChange}>
            <option value="">{t("O'zim")}</option>
            {family.map((m) => <option key={m.id} value={m.id}>{m.fullName}</option>)}
          </Field>
        )}
        <Field label={t('Davr')} name="period" as="select" value={form.period} onChange={onChange}>
          <option value="all">{t('Barcha vaqt')}</option>
          <option value="year">{t('Oxirgi 1 yil')}</option>
          <option value="custom">{t('Sanalarni tanlash')}</option>
        </Field>
        {form.period === 'custom' && (
          <div className="form-grid">
            <Field label={t('Dan')} name="from" type="date" value={form.from} onChange={onChange} />
            <Field label={t('Gacha')} name="to" type="date" value={form.to} onChange={onChange} />
          </div>
        )}
        <label className="checkbox">
          <input type="checkbox" name="attachments" checked={form.attachments} onChange={onChange} />
          {t("Yuklangan tahlil fayllarini (PDF va rasmlar) ham qo'shish")}
        </label>
        <div className="modal-actions">
          <button type="button" className="btn btn-ghost" onClick={onClose}>{t('Bekor qilish')}</button>
          <button type="submit" className="btn btn-primary" disabled={busy}>
            {busy ? t('Tayyorlanmoqda') : t('PDF yuklab olish')}
          </button>
        </div>
      </form>
    </Modal>
  )
}
