import { useState } from 'react'
import { doctorPanelApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { t } from '../../i18n/index.js'

const blank = (v) => !v || !String(v).trim()
const toItem = (i) => ({
  drugName: i.drugName ?? '', dosage: i.dosage ?? '', frequency: i.frequency ?? '', duration: i.duration ?? '',
  note: i.note ?? '', timesPerDay: i.timesPerDay == null ? '' : String(i.timesPerDay), days: i.days == null ? '' : String(i.days),
})

/**
 * Tibbiy karta ustida: shablondan to'ldirish va joriy yozuvni shablon qilib saqlash.
 * Shablon bo'sh maydonlarni to'ldiradi va retseptga dorilarni qo'shadi; yozilgan matnni o'chirmaydi.
 */
export default function TemplateBar({ form, onApply }) {
  const { data: templates, reload } = useLoad(() => doctorPanelApi.templates(), [])
  const [picked, setPicked] = useState('')
  const [saving, setSaving] = useState(false)
  const [name, setName] = useState('')
  const [message, setMessage] = useState(null)

  const apply = () => {
    const tpl = templates?.find((x) => String(x.id) === picked)
    if (!tpl) return
    onApply({
      complaints: blank(form.complaints) ? (tpl.complaints ?? '') : form.complaints,
      diagnosis: blank(form.diagnosis) ? (tpl.diagnosis ?? '') : form.diagnosis,
      icd10Code: blank(form.icd10Code) ? (tpl.icd10Code ?? '') : form.icd10Code,
      recommendations: blank(form.recommendations) ? (tpl.recommendations ?? '') : form.recommendations,
      items: [...form.items.filter((i) => !blank(i.drugName)), ...tpl.items.map(toItem)].slice(0, 20),
    })
    setMessage({ ok: true, text: t("\"{0}\" shabloni qo'llandi. Tekshirib, kerak bo'lsa o'zgartiring.", { 0: tpl.name }) })
    setPicked('')
  }

  const save = async () => {
    setMessage(null)
    try {
      await doctorPanelApi.createTemplate({
        name: name.trim(),
        complaints: form.complaints, diagnosis: form.diagnosis, icd10Code: form.icd10Code.trim().toUpperCase(),
        recommendations: form.recommendations,
        items: form.items.filter((i) => !blank(i.drugName)).map((i) => ({
          drugName: i.drugName, dosage: i.dosage || null, frequency: i.frequency || null, duration: i.duration || null,
          note: i.note || null, timesPerDay: i.timesPerDay && i.days ? Number(i.timesPerDay) : null,
          days: i.timesPerDay && i.days ? Number(i.days) : null,
        })),
      })
      setMessage({ ok: true, text: t("\"{0}\" shabloni saqlandi.", { 0: name.trim() }) })
      setSaving(false)
      setName('')
      reload()
    } catch (err) {
      setMessage({ ok: false, text: err.message })
    }
  }

  return (
    <div className="template-bar">
      <div className="template-row">
        <select aria-label={t("Shablonni tanlang")} value={picked} onChange={(e) => setPicked(e.target.value)}>
          <option value="">{t("Shablondan to'ldirish…")}</option>
          {(templates ?? []).map((tpl) => <option key={tpl.id} value={tpl.id}>{tpl.name}</option>)}
        </select>
        <button type="button" className="btn btn-ghost btn-sm" disabled={!picked} onClick={apply}>{t("Qo'llash")}</button>
        <button type="button" className="btn btn-ghost btn-sm" onClick={() => setSaving((s) => !s)}>
          {saving ? t("Bekor qilish") : t("Shablon sifatida saqlash")}
        </button>
      </div>
      {saving && (
        <div className="template-row">
          <input aria-label={t("Shablon nomi")} placeholder={t("Shablon nomi, masalan: ORVI")} value={name} maxLength={100}
            onChange={(e) => setName(e.target.value)} />
          <button type="button" className="btn btn-primary btn-sm" disabled={!name.trim() || blank(form.diagnosis) && form.items.length === 0} onClick={save}>{t("Saqlash")}</button>
        </div>
      )}
      {message && <p className={`small ${message.ok ? 'muted' : 'field-error'}`} role="status">{message.text}</p>}
    </div>
  )
}
