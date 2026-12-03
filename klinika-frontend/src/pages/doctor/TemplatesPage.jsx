import { useState } from 'react'
import { doctorPanelApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Modal from '../../components/Modal.jsx'
import Field from '../../components/Field.jsx'
import { t } from '../../i18n/index.js'

const blankItem = () => ({ drugName: '', dosage: '', frequency: '', duration: '', timesPerDay: '', days: '' })
const orNull = (v) => (v && String(v).trim() ? String(v).trim() : null)

/** Shifokorning shaxsiy shablonlari: tez-tez uchraydigan tashxis va retsept to'plamlari. Boshqa shifokor ko'rmaydi. */
export default function TemplatesPage() {
  const { data, error, loading, reload } = useLoad(() => doctorPanelApi.templates(), [], 'doc:templates')
  const [editing, setEditing] = useState(null) // null | 'new' | template
  const [notice, setNotice] = useState(null)
  const [actionError, setActionError] = useState(null)

  const remove = async (tpl) => {
    if (!window.confirm(t("\"{0}\" shablonini o'chirasizmi?", { 0: tpl.name }))) return
    setActionError(null)
    try {
      await doctorPanelApi.removeTemplate(tpl.id)
      setNotice(t("\"{0}\" o'chirildi", { 0: tpl.name }))
      reload()
    } catch (err) {
      setActionError(err.message)
    }
  }

  return (
    <div className="container page">
      <div className="page-head">
        <h1>{t("Shablonlar")}</h1>
        <button type="button" className="btn btn-primary" onClick={() => setEditing('new')}>{t("Yangi shablon")}</button>
      </div>
      <p className="muted measure">
        {t("Shablon — tashxis, tavsiya va retsept to'plami. Tibbiy kartani to'ldirayotganda \"Shablondan to'ldirish\" orqali bir bosishda qo'llaysiz.")}
      </p>
      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
      <Alert onClose={() => setActionError(null)}>{actionError}</Alert>
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : data?.length === 0 ? (
        <EmptyState title={t("Shablonlar yo'q")}>{t("Tibbiy kartani to'ldirib, \"Shablon sifatida saqlash\" tugmasini ham bosishingiz mumkin.")}</EmptyState>
      ) : data && (
        <ul className="template-list">
          {data.map((tpl) => (
            <li key={tpl.id} className="panel">
              <div className="template-head">
                <h2 className="h4">{tpl.name}</h2>
                <div className="row-actions">
                  <button type="button" className="btn btn-ghost btn-sm" onClick={() => setEditing(tpl)}>{t("Tahrirlash")}</button>
                  <button type="button" className="btn btn-ghost btn-sm" onClick={() => remove(tpl)}>{t("O'chirish")}</button>
                </div>
              </div>
              {tpl.diagnosis && <p><strong>{t("Tashxis:")}</strong> {tpl.diagnosis}{tpl.icd10Code && ` (${tpl.icd10Code})`}</p>}
              {tpl.items.length > 0 && (
                <p className="muted small">{t("Retsept: {0}", { 0: tpl.items.map((i) => [i.drugName, i.dosage].filter(Boolean).join(' ')).join('; ') })}</p>
              )}
            </li>
          ))}
        </ul>
      )}
      {editing && (
        <TemplateDialog template={editing === 'new' ? null : editing} onClose={() => setEditing(null)}
          onSaved={(msg) => { setEditing(null); setNotice(msg); reload() }} />
      )}
    </div>
  )
}

function TemplateDialog({ template, onClose, onSaved }) {
  const [f, setF] = useState({
    name: template?.name ?? '', complaints: template?.complaints ?? '', diagnosis: template?.diagnosis ?? '',
    icd10Code: template?.icd10Code ?? '', recommendations: template?.recommendations ?? '',
    items: (template?.items ?? []).map((i) => ({
      drugName: i.drugName ?? '', dosage: i.dosage ?? '', frequency: i.frequency ?? '', duration: i.duration ?? '',
      timesPerDay: i.timesPerDay == null ? '' : String(i.timesPerDay), days: i.days == null ? '' : String(i.days),
    })),
  })
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const [fieldErrors, setFieldErrors] = useState({})
  const on = (e) => setF({ ...f, [e.target.name]: e.target.value })
  const setItem = (i, patch) => setF({ ...f, items: f.items.map((x, j) => (j === i ? { ...x, ...patch } : x)) })

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    setFieldErrors({})
    const body = {
      name: f.name.trim(), complaints: orNull(f.complaints), diagnosis: orNull(f.diagnosis),
      icd10Code: f.icd10Code.trim().toUpperCase(), recommendations: orNull(f.recommendations),
      items: f.items.filter((i) => i.drugName.trim()).map((i) => ({
        drugName: i.drugName.trim(), dosage: orNull(i.dosage), frequency: orNull(i.frequency), duration: orNull(i.duration),
        note: null, timesPerDay: i.timesPerDay && i.days ? Number(i.timesPerDay) : null, days: i.timesPerDay && i.days ? Number(i.days) : null,
      })),
    }
    try {
      if (template) await doctorPanelApi.updateTemplate(template.id, body)
      else await doctorPanelApi.createTemplate(body)
      onSaved(t("\"{0}\" saqlandi", { 0: body.name }))
    } catch (err) {
      setError(err.message)
      setFieldErrors(err.fieldErrors ?? {})
      setBusy(false)
    }
  }

  return (
    <Modal title={template ? t("Shablonni tahrirlash") : t("Yangi shablon")} onClose={onClose}
      footer={<button type="submit" form="template-form" className="btn btn-primary" disabled={busy || !f.name.trim()}>{busy ? t("Saqlanmoqda") : t("Saqlash")}</button>}>
      <form id="template-form" className="stack" onSubmit={submit} noValidate>
        <Alert>{error}</Alert>
        <Field label={t("Shablon nomi")} name="name" value={f.name} onChange={on} error={fieldErrors.name} maxLength={100} required />
        <Field label={t("Shikoyatlar")} name="complaints" as="textarea" rows={2} value={f.complaints} onChange={on} maxLength={2000} />
        <Field label={t("Tashxis")} name="diagnosis" as="textarea" rows={2} value={f.diagnosis} onChange={on} maxLength={2000} />
        <Field label={t("XKT-10 kodi")} name="icd10Code" value={f.icd10Code} onChange={on} error={fieldErrors.icd10Code} placeholder="J06" />
        <Field label={t("Tavsiyalar")} name="recommendations" as="textarea" rows={3} value={f.recommendations} onChange={on} maxLength={4000} />
        <fieldset className="rx">
          <legend>{t("Retsept")}</legend>
          {f.items.map((item, i) => (
            <div key={i} className="rx-item">
              <div className="rx-item-head">
                <span className="rx-num">{i + 1}</span>
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => setF({ ...f, items: f.items.filter((_, j) => j !== i) })}>{t("Olib tashlash")}</button>
              </div>
              <div className="form-grid">
                <Field label={t("Dori nomi")} id={`t-drug-${i}`} className="span-2" value={item.drugName} maxLength={150}
                  onChange={(e) => setItem(i, { drugName: e.target.value })} />
                <Field label={t("Doza")} id={`t-dose-${i}`} value={item.dosage} maxLength={100} onChange={(e) => setItem(i, { dosage: e.target.value })} />
                <Field label={t("Muddat")} id={`t-dur-${i}`} value={item.duration} maxLength={100} onChange={(e) => setItem(i, { duration: e.target.value })} />
                <Field label={t("Qabul qilish tartibi")} id={`t-freq-${i}`} className="span-2" value={item.frequency} maxLength={100}
                  onChange={(e) => setItem(i, { frequency: e.target.value })} />
                <Field label={t("Eslatma: kuniga")} id={`t-tpd-${i}`} as="select" value={item.timesPerDay} onChange={(e) => setItem(i, { timesPerDay: e.target.value })}>
                  <option value="">{t("Eslatmasiz")}</option>
                  {[1, 2, 3, 4, 5, 6].map((n) => <option key={n} value={n}>{t("{0} mahal", { 0: n })}</option>)}
                </Field>
                <Field label={t("Eslatma: necha kun")} id={`t-days-${i}`} type="number" min="1" max="365" value={item.days} disabled={!item.timesPerDay}
                  onChange={(e) => setItem(i, { days: e.target.value })} />
              </div>
            </div>
          ))}
          <button type="button" className="btn btn-ghost btn-sm" disabled={f.items.length >= 20}
            onClick={() => setF({ ...f, items: [...f.items, blankItem()] })}>{t("Dori qo'shish")}</button>
        </fieldset>
      </form>
    </Modal>
  )
}
