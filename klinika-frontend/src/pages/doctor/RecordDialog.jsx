import { useEffect, useState } from 'react'
import { doctorPanelApi, stockApi } from '../../api/endpoints.js'
import { can, useAuth } from '../../auth/AuthContext.jsx'
import { useLoad } from '../../hooks/useLoad.js'
import Modal from '../../components/Modal.jsx'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import Loading from '../../components/Loading.jsx'
import { HealthBanner } from '../../components/HealthProfile.jsx'
import { formatDate, formatDateTime, isActiveStatus } from '../../utils/format.js'
import { drugDetails } from '../../utils/rx.js'
import { t, td } from '../../i18n/index.js'
import TemplateBar from './TemplateBar.jsx'
import { Icd10Field } from './Icd10Field.jsx'
import OrdersDialog from './OrdersDialog.jsx'
import DocumentsDialog from './DocumentsDialog.jsx'
import PatientHistoryDialog from './PatientHistoryDialog.jsx'
import RecordAmendments from './RecordAmendments.jsx'

// frequency va duration: eski yozuvlardagi erkin matn. Yangi dorida "kuniga" va "kun" tanlanadi.
const emptyItem = () => ({ drugName: '', dosage: '', timesPerDay: '', days: '', note: '', stockItemId: '', quantity: '', frequency: '', duration: '' })
const toForm = (i) => ({ ...emptyItem(), ...Object.fromEntries(Object.entries(i).map(([k, v]) => [k, v == null ? '' : String(v)])) })
const orNull = (v) => (v && String(v).trim() ? String(v).trim() : null)

/**
 * Qabul oynasi: shifokor bitta joyda bemor haqida qisqacha ko'radi va tashrifni yozadi.
 * Chapda: allergiya, yoshi, oldingi tashriflar. O'ngda: shikoyat, tashxis, tavsiya, dorilar.
 * Tahlil, yo'llanma va ma'lumotnoma shu yerdan ochiladi; "Saqlash va qabulni tugatish" bitta bosishda.
 */
export default function RecordDialog({ appointment, onClose, onSaved }) {
  const { patientId, familyMemberId } = appointment
  const { data, error: loadError, loading } = useLoad(() => doctorPanelApi.record(appointment.id), [appointment.id])
  // Ombor ruxsati olib qo'yilgan shifokorda ombor bilan bog'liq hech narsa so'ralmaydi va ko'rinmaydi (16.12)
  const { user } = useAuth()
  const canStock = can(user, 'STOCK')
  const { data: stock } = useLoad(() => (canStock ? stockApi.items(true).catch(() => []) : Promise.resolve([])), [canStock])
  const { data: health } = useLoad(() => doctorPanelApi.healthProfile(patientId, familyMemberId).catch(() => null), [patientId, familyMemberId])
  const { data: history } = useLoad(() => doctorPanelApi.patientRecords(patientId, familyMemberId).catch(() => []), [patientId, familyMemberId])
  const drugs = (stock ?? []).filter((i) => i.kind === 'DRUG')
  const stockOf = (id) => drugs.find((d) => String(d.id) === String(id))
  const earlier = (history ?? []).filter((r) => r.appointmentId !== appointment.id)
  const lastRx = earlier.find((r) => r.items?.length > 0)

  const [form, setForm] = useState(null)
  const [saved, setSaved] = useState(false) // serverdagi holat formadagi bilan bir xil
  const [dirty, setDirty] = useState(false) // shifokor biror narsani o'zgartirdi
  const [message, setMessage] = useState(null)
  const [fieldErrors, setFieldErrors] = useState({})
  const [busy, setBusy] = useState(false)
  const [meta, setMeta] = useState({ locked: false, freeEditUntil: null, amendments: [] })
  const [amendReason, setAmendReason] = useState('')
  const [extra, setExtra] = useState(null) // 'orders' | 'refs' | 'certs' | 'history'
  const [confirmClose, setConfirmClose] = useState(false)
  const canFinish = isActiveStatus(appointment.status)

  useEffect(() => {
    if (!data) return
    setMeta({ locked: data.locked, freeEditUntil: data.freeEditUntil, amendments: data.amendments })
    setForm({
      complaints: data.complaints ?? '',
      diagnosis: data.diagnosis ?? '',
      icd10Code: data.icd10Code ?? '',
      recommendations: data.recommendations ?? '',
      items: data.items.map(toForm),
    })
    setSaved(!!data.id)
    setDirty(false)
  }, [data])

  const change = (patch) => {
    setForm((f) => ({ ...f, ...patch }))
    setSaved(false)
    setDirty(true)
    setMessage(null)
    setConfirmClose(false)
  }
  const onChange = (e) => change({ [e.target.name]: e.target.value })
  const changeItem = (index, patch) => change({ items: form.items.map((item, i) => (i === index ? { ...item, ...patch } : item)) })
  const pickDrug = (index, name) => {
    const match = drugs.find((d) => d.name.toLowerCase() === name.trim().toLowerCase())
    changeItem(index, { drugName: name, stockItemId: match ? String(match.id) : '', quantity: match ? form.items[index].quantity : '' })
  }
  const repeatLast = () => {
    const copied = lastRx.items.map((i) => {
      const item = toForm(i)
      const match = drugs.find((d) => d.name.toLowerCase() === item.drugName.toLowerCase())
      return { ...item, stockItemId: match ? String(match.id) : '', quantity: '' }
    })
    change({ items: [...form.items.filter((i) => i.drugName.trim()), ...copied] })
  }

  const persist = async () => {
    const result = await doctorPanelApi.saveRecord(appointment.id, {
      complaints: orNull(form.complaints),
      diagnosis: form.diagnosis,
      icd10Code: form.icd10Code.trim().toUpperCase(),
      recommendations: orNull(form.recommendations),
      items: form.items
        .filter((i) => i.drugName.trim() || i.dosage.trim() || i.note.trim())
        .map((i) => ({
          drugName: i.drugName, dosage: orNull(i.dosage), note: orNull(i.note),
          frequency: orNull(i.frequency), duration: orNull(i.duration),
          timesPerDay: i.timesPerDay ? Number(i.timesPerDay) : null,
          days: i.days ? Number(i.days) : null,
          stockItemId: i.stockItemId ? Number(i.stockItemId) : null,
          quantity: i.stockItemId && i.quantity ? Number(i.quantity) : null,
        })),
      amendReason: meta.locked ? orNull(amendReason) : null,
    })
    setMeta({ locked: result.locked, freeEditUntil: result.freeEditUntil, amendments: result.amendments })
    setAmendReason('')
    setSaved(true)
    setDirty(false)
  }

  // finish: saqlangandan keyin qabulni ham yakunlaydi va oynani yopadi
  const save = async (finish) => {
    setBusy(true)
    setMessage(null)
    setFieldErrors({})
    try {
      if (!saved) await persist()
      if (finish) {
        await doctorPanelApi.complete(appointment.id)
        onSaved()
        onClose()
        return
      }
      setMessage({ tone: 'success', text: t("Saqlandi. Bemor xulosani o'z kabinetida ko'radi.") })
      onSaved()
    } catch (err) {
      setFieldErrors(err.fieldErrors ?? {})
      setMessage({ tone: 'error', text: err.message })
    } finally {
      setBusy(false)
    }
  }

  const requestClose = () => (dirty && !saved ? setConfirmClose(true) : onClose())
  const onKeyDown = (e) => {
    if ((e.ctrlKey || e.metaKey) && e.key === 'Enter' && form && !busy) {
      e.preventDefault()
      save(false)
    }
  }

  const age = health?.birthDate ? yearsSince(health.birthDate) : null

  return (
    <Modal
      wide
      title={appointment.patientName}
      onClose={requestClose}
      footer={confirmClose ? (
        <>
          <span className="foot-note">{t("Saqlanmagan o'zgarishlar bor.")}</span>
          <button type="button" className="btn btn-ghost" onClick={onClose}>{t("Saqlamasdan yopish")}</button>
          <button type="button" className="btn btn-primary" onClick={() => setConfirmClose(false)}>{t("Qaytish")}</button>
        </>
      ) : (
        <>
          <button type="button" className="btn btn-ghost" onClick={requestClose}>{t("Yopish")}</button>
          {saved && (
            <button type="button" className="btn btn-ghost" onClick={() => doctorPanelApi.recordPdf(appointment.id).catch((e) => setMessage({ tone: 'error', text: e.message }))}>
              {t("PDF")}
            </button>
          )}
          <button type="button" className={`btn ${canFinish ? 'btn-ghost' : 'btn-primary'}`} disabled={busy || !form || saved} onClick={() => save(false)}>
            {busy ? t("Saqlanmoqda") : saved ? t("Saqlangan") : meta.locked ? t("Tuzatishni saqlash") : t("Saqlash")}
          </button>
          {canFinish && (
            <button type="button" className="btn btn-primary" disabled={busy || !form} onClick={() => save(true)}>
              {saved ? t("Qabulni tugatish") : t("Saqlash va qabulni tugatish")}
            </button>
          )}
        </>
      )}
    >
      <div className="visit-workspace">
        <aside className="visit-side" aria-label={t("Bemor haqida")}>
          <p className="muted small">
            {formatDateTime(appointment.startAt)}{appointment.serviceName && `, ${td(appointment.serviceName)}`}
          </p>
          {(age !== null || health?.bloodGroup) && (
            <p className="visit-facts">
              {[age !== null && t("{0} yosh", { 0: age }),
                health?.bloodGroup && t("Qon: {0}{1}", { 0: health.bloodGroup, 1: health.rh === 'POSITIVE' ? '+' : health.rh === 'NEGATIVE' ? '−' : '' })]
                .filter(Boolean).join(' · ')}
            </p>
          )}
          <HealthBanner profile={health} />
          {health?.currentMedications && (
            <p className="small"><span className="muted">{t("Doimiy dorilar")}:</span> {health.currentMedications}</p>
          )}

          <h3 className="side-title">{t("Oldingi tashriflar")}</h3>
          {!history ? <Loading /> : earlier.length === 0 ? (
            <p className="muted small">{t("Klinikadagi birinchi tashrifi.")}</p>
          ) : (
            <ul className="side-visits">
              {earlier.slice(0, 5).map((r) => (
                <li key={r.id}>
                  <details>
                    <summary>
                      <span className="small muted">{formatDate(r.visitAt)} · {r.doctorName}</span>
                      <span>{r.diagnosis || t("Tashxis yozilmagan")}</span>
                    </summary>
                    <div className="small side-visit-body">
                      {r.complaints && <p><span className="muted">{t("Shikoyatlar")}:</span> {r.complaints}</p>}
                      {r.recommendations && <p><span className="muted">{t("Tavsiyalar")}:</span> {r.recommendations}</p>}
                      {r.items?.length > 0 && (
                        <ul>{r.items.map((i, k) => <li key={k}><strong>{i.drugName}</strong> {drugDetails(i)}</li>)}</ul>
                      )}
                    </div>
                  </details>
                </li>
              ))}
            </ul>
          )}
          <button type="button" className="btn btn-ghost btn-sm" onClick={() => setExtra('history')}>
            {t("To'liq tarix va tahlillar")}
          </button>
        </aside>

        <div className="visit-main">
          <Alert>{loadError?.message}</Alert>
          {loading || !form ? (!loadError && <Loading />) : (
            <form id="record-form" className="stack" onSubmit={(e) => { e.preventDefault(); save(false) }} onKeyDown={onKeyDown} noValidate>
              <TemplateBar form={form} onApply={(patch) => change(patch)} />

              <Field label={t("Shikoyatlar")} name="complaints" as="textarea" rows={2} maxLength={2000} value={form.complaints}
                onChange={onChange} error={fieldErrors.complaints} />
              <Field label={t("Tashxis")} name="diagnosis" as="textarea" rows={2} maxLength={2000} value={form.diagnosis}
                onChange={onChange} error={fieldErrors.diagnosis} />
              <Icd10Field
                value={form.icd10Code}
                error={fieldErrors.icd10Code}
                onChange={(code) => change({ icd10Code: code })}
                onPick={(c) => change({ icd10Code: c.code, diagnosis: form.diagnosis.trim() ? form.diagnosis : c.name })}
              />
              <Field label={t("Tavsiyalar")} name="recommendations" as="textarea" rows={3} maxLength={4000}
                value={form.recommendations} onChange={onChange} error={fieldErrors.recommendations} />

              <fieldset className="rx">
                <legend>{t("Dorilar")}</legend>
                <datalist id="stock-drugs">{drugs.map((d) => <option key={d.id} value={d.name} />)}</datalist>
                {form.items.length === 0 && <p className="muted small">{t("Dori yozilmagan.")}</p>}
                {form.items.map((item, i) => {
                  const st = item.stockItemId && stockOf(item.stockItemId)
                  const legacy = [item.frequency, item.duration].filter(Boolean).join(', ')
                  return (
                    <div key={i} className="rx-row">
                      <Field label={t("Dori nomi")} id={`drug-${i}`} value={item.drugName} maxLength={150} className="rx-name"
                        list="stock-drugs" autoComplete="off" onChange={(e) => pickDrug(i, e.target.value)}
                        error={fieldErrors[`items[${i}].drugName`]} />
                      <Field label={t("Doza")} id={`dose-${i}`} placeholder="500 mg" value={item.dosage} maxLength={100}
                        onChange={(e) => changeItem(i, { dosage: e.target.value })} />
                      <Field label={t("Kuniga")} id={`tpd-${i}`} as="select" value={item.timesPerDay}
                        onChange={(e) => changeItem(i, { timesPerDay: e.target.value })}>
                        <option value="">—</option>
                        {[1, 2, 3, 4, 5, 6].map((n) => <option key={n} value={n}>{t("{0} mahal", { 0: n })}</option>)}
                      </Field>
                      <Field label={t("Necha kun")} id={`days-${i}`} type="number" min="1" max="365" value={item.days}
                        onChange={(e) => changeItem(i, { days: e.target.value })} />
                      <Field label={t("Qanday ichish")} id={`note-${i}`} placeholder={t("ovqatdan keyin")} value={item.note} maxLength={200}
                        className="rx-note" onChange={(e) => changeItem(i, { note: e.target.value })} />
                      <button type="button" className="icon-btn rx-remove" aria-label={t("Olib tashlash")} title={t("Olib tashlash")}
                        onClick={() => change({ items: form.items.filter((_, j) => j !== i) })}>×</button>
                      {legacy && <p className="muted small rx-extra">{t("Avval yozilgan: {0}", { 0: legacy })}</p>}
                      {st && (
                        <div className="rx-extra rx-stock">
                          <span className="small">{t("Klinika beradi")}:</span>
                          <input type="number" min="0.01" step="any" className="input input-sm" aria-label={t("Miqdor")}
                            value={item.quantity} onChange={(e) => changeItem(i, { quantity: e.target.value })}
                            placeholder={item.timesPerDay && item.days ? String(Number(item.timesPerDay) * Number(item.days)) : '1'} />
                          <span className="small muted">{t("{0} (omborda {1})", { 0: st.unit, 1: Number(st.available) })}</span>
                          {fieldErrors[`items[${i}].quantity`] && <span className="field-error">{fieldErrors[`items[${i}].quantity`]}</span>}
                        </div>
                      )}
                    </div>
                  )
                })}
                <div className="actions">
                  <button type="button" className="btn btn-ghost btn-sm" disabled={form.items.length >= 20}
                    onClick={() => change({ items: [...form.items, emptyItem()] })}>
                    {t("Dori qo'shish")}
                  </button>
                  {lastRx && (
                    <button type="button" className="btn btn-ghost btn-sm" onClick={repeatLast}>
                      {t("Oldingi retseptni takrorlash ({0})", { 0: formatDate(lastRx.visitAt) })}
                    </button>
                  )}
                </div>
                {form.items.length > 0 && (
                  <p className="muted small">{t("\"Kuniga\" va \"Necha kun\" to'ldirilsa, bemorga Telegram orqali ichish vaqti eslatiladi.")}</p>
                )}
              </fieldset>

              <div className="visit-extras">
                <span className="muted small">{t("Qo'shimcha")}:</span>
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => setExtra('orders')}>{t("Tahlil / qayta qabul")}</button>
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => setExtra('refs')}>{t("Yo'llanma")}</button>
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => setExtra('certs')}>{t("Ma'lumotnoma")}</button>
              </div>

              <RecordAmendments appointmentId={appointment.id} meta={meta} saved={saved}
                amendReason={amendReason} onReason={(v) => { setAmendReason(v); setMessage(null) }}
                onError={(text) => setMessage({ tone: 'error', text })} />

              {message && <Alert tone={message.tone}>{message.text}</Alert>}
              <p className="muted small kbd-hint">{t("Ctrl + Enter: saqlash")}</p>
            </form>
          )}
        </div>
      </div>

      {extra === 'orders' && <OrdersDialog appointment={appointment} onClose={() => setExtra(null)} />}
      {(extra === 'refs' || extra === 'certs') && (
        <DocumentsDialog appointment={appointment} initialTab={extra} onClose={() => setExtra(null)} />
      )}
      {extra === 'history' && <PatientHistoryDialog appointment={appointment} onClose={() => setExtra(null)} />}
    </Modal>
  )
}

function yearsSince(isoDate) {
  const born = new Date(isoDate)
  const now = new Date()
  let years = now.getFullYear() - born.getFullYear()
  if (now.getMonth() < born.getMonth() || (now.getMonth() === born.getMonth() && now.getDate() < born.getDate())) years--
  return years >= 0 && years < 130 ? years : null
}
