import { useEffect, useState } from 'react'
import { useLoad } from '../hooks/useLoad.js'
import Alert from './Alert.jsx'
import Field from './Field.jsx'
import Loading from './Loading.jsx'
import { formatAge } from '../utils/format.js'
import { t } from '../i18n/index.js'

const nullIfEmpty = (v) => (v == null || String(v).trim() === '' ? null : v)
const num = (v) => (v === '' || v == null ? null : Number(v))

/** Xavfli belgilar (allergiya, surunkali kasallik): shifokor va bemor tez ko'rishi uchun. */
export function HealthBanner({ profile }) {
  if (!profile) return null
  const parts = []
  if (profile.allergies) parts.push(t("Allergiya: {0}", { 0: profile.allergies }))
  if (profile.chronicConditions) parts.push(t("Surunkali kasalliklar: {0}", { 0: profile.chronicConditions }))
  if (parts.length === 0) return null
  return <div className="alert-banner" role="note">⚠ {parts.join(' · ')}</div>
}

/**
 * Sog'liq profili: qon guruhi, bo'y/vazn, allergiya, surunkali kasalliklar, doimiy dorilar.
 * api: { get(), save(data) }. Bemor ham, shifokor ham bir xil forma bilan to'ldiradi.
 */
export default function HealthProfile({ api, deps = [], compact = false, onSaved }) {
  const { data, error, loading, reload } = useLoad(() => api.get(), deps)
  const [form, setForm] = useState(null)
  const [message, setMessage] = useState(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (!data) return
    setForm({
      birthDate: data.birthDate ?? '', gender: data.gender ?? '', bloodGroup: data.bloodGroup ?? '', rh: data.rh ?? '',
      heightCm: data.heightCm ?? '', weightKg: data.weightKg ?? '', allergies: data.allergies ?? '',
      chronicConditions: data.chronicConditions ?? '', currentMedications: data.currentMedications ?? '', notes: data.notes ?? '',
    })
  }, [data])

  const onChange = (e) => {
    setForm({ ...form, [e.target.name]: e.target.value })
    setMessage(null)
  }

  const save = async (e) => {
    e.preventDefault()
    setBusy(true)
    try {
      await api.save({
        ...Object.fromEntries(Object.entries(form).map(([k, v]) => [k, nullIfEmpty(v)])),
        heightCm: num(form.heightCm), weightKg: num(form.weightKg),
      })
      setMessage({ tone: 'success', text: t("Saqlandi") })
      reload()
      onSaved?.()
    } catch (err) {
      setMessage({ tone: 'error', text: err.fieldErrors ? Object.values(err.fieldErrors)[0] : err.message })
    } finally {
      setBusy(false)
    }
  }

  if (loading && !form) return <Loading />
  if (!form) return <Alert>{error?.message}</Alert>
  const bmi = form.heightCm && form.weightKg ? Number(form.weightKg) / (Number(form.heightCm) / 100) ** 2 : null

  return (
    <form className="stack" onSubmit={save}>
      {!compact && (
        <p className="muted small">
          {t("Bu ma'lumotlar shifokorga to'g'ri tashxis va dori tanlashda yordam beradi. Faqat bilganingizni to'ldiring.")}
        </p>
      )}
      <div className="grid-2">
        <Field label={t("Tug'ilgan sana")} name="birthDate" type="date" value={form.birthDate} onChange={onChange}
          hint={form.birthDate ? formatAge(form.birthDate) : undefined} />
        <Field label={t("Jinsi")} name="gender" as="select" value={form.gender} onChange={onChange}>
          <option value="">{t("Ko'rsatilmagan")}</option>
          <option value="MALE">{t("Erkak")}</option>
          <option value="FEMALE">{t("Ayol")}</option>
        </Field>
        <Field label={t("Qon guruhi")} name="bloodGroup" as="select" value={form.bloodGroup} onChange={onChange}>
          <option value="">{t("Bilmayman")}</option>
          {['O', 'A', 'B', 'AB'].map((g) => <option key={g} value={g}>{g}</option>)}
        </Field>
        <Field label={t("Rezus-omil")} name="rh" as="select" value={form.rh} onChange={onChange}>
          <option value="">{t("Bilmayman")}</option>
          <option value="POSITIVE">{t("Musbat (+)")}</option>
          <option value="NEGATIVE">{t("Manfiy (−)")}</option>
        </Field>
        <Field label={t("Bo'yi (sm)")} name="heightCm" type="number" min="30" max="260" value={form.heightCm} onChange={onChange} />
        <Field label={t("Vazni (kg)")} name="weightKg" type="number" min="1" max="500" step="0.1" value={form.weightKg} onChange={onChange}
          hint={bmi ? t("Tana vazn indeksi: {0}", { 0: bmi.toFixed(1) }) : undefined} />
      </div>
      <Field label={t("Allergiya")} name="allergies" as="textarea" rows={2} maxLength={1000} value={form.allergies} onChange={onChange}
        placeholder={t("Masalan: penitsillin, yong'oq, chang")} hint={t("Dori, oziq-ovqat yoki boshqa narsaga allergiya")} />
      <Field label={t("Surunkali kasalliklar")} name="chronicConditions" as="textarea" rows={2} maxLength={1000}
        value={form.chronicConditions} onChange={onChange} placeholder={t("Masalan: gipertoniya, qandli diabet")} />
      <Field label={t("Doimiy qabul qiladigan dorilar")} name="currentMedications" as="textarea" rows={2} maxLength={1000}
        value={form.currentMedications} onChange={onChange} />
      {!compact && <Field label={t("Qo'shimcha izoh")} name="notes" as="textarea" rows={2} maxLength={1000} value={form.notes} onChange={onChange} />}
      {message && <Alert tone={message.tone} onClose={() => setMessage(null)}>{message.text}</Alert>}
      <div><button type="submit" className="btn btn-primary" disabled={busy}>{busy ? t("Saqlanmoqda") : t("Saqlash")}</button></div>
    </form>
  )
}
