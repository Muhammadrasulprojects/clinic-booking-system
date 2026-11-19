import { useEffect, useState } from 'react'
import { doctorPanelApi, stockApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Modal from '../../components/Modal.jsx'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import Loading from '../../components/Loading.jsx'
import { formatDateTime } from '../../utils/format.js'
import TemplateBar from './TemplateBar.jsx'

const emptyItem = () => ({ drugName: '', dosage: '', frequency: '', duration: '', note: '', timesPerDay: '', days: '', stockItemId: '', quantity: '' })
const orNull = (v) => (v && v.trim() ? v.trim() : null)

/** Shifokor tashrif bo'yicha tibbiy yozuvni to'ldiradi: shikoyat, tashxis (XKT-10), tavsiya va retsept. */
export default function RecordDialog({ appointment, onClose, onSaved }) {
  const { data, error: loadError, loading } = useLoad(() => doctorPanelApi.record(appointment.id), [appointment.id])
  // Ombordagi dorilar: nomi mos kelsa, retsept saqlanganda avtomatik beriladi
  const { data: stock } = useLoad(() => stockApi.items(true).catch(() => []), [])
  const drugs = (stock ?? []).filter((i) => i.kind === 'DRUG')
  const stockOf = (id) => drugs.find((d) => String(d.id) === String(id))
  const pickDrug = (index, name) => {
    const match = drugs.find((d) => d.name.toLowerCase() === name.trim().toLowerCase())
    changeItem(index, { drugName: name, stockItemId: match ? String(match.id) : '', quantity: match ? form.items[index].quantity : '' })
  }
  const [form, setForm] = useState(null)
  const [saved, setSaved] = useState(false) // serverdagi holat formadagi bilan bir xilmi
  const [message, setMessage] = useState(null)
  const [fieldErrors, setFieldErrors] = useState({})
  const [busy, setBusy] = useState(false)
  // Serverdagi yozuv holati: yopilganmi (24 soat o'tgan) va tuzatishlar tarixi
  const [meta, setMeta] = useState({ locked: false, freeEditUntil: null, amendments: [] })
  const [amendReason, setAmendReason] = useState('')
  const [revisions, setRevisions] = useState(null) // null: hali ochilmagan

  useEffect(() => {
    if (!data) return
    setMeta({ locked: data.locked, freeEditUntil: data.freeEditUntil, amendments: data.amendments })
    setForm({
      complaints: data.complaints ?? '',
      diagnosis: data.diagnosis ?? '',
      icd10Code: data.icd10Code ?? '',
      recommendations: data.recommendations ?? '',
      items: data.items.map((i) => ({ ...emptyItem(), ...Object.fromEntries(Object.entries(i).map(([k, v]) => [k, v == null ? '' : String(v)])) })),
    })
    setSaved(!!data.id)
  }, [data])

  const change = (patch) => {
    setForm((f) => ({ ...f, ...patch }))
    setSaved(false)
    setMessage(null)
  }
  const onChange = (e) => change({ [e.target.name]: e.target.value })
  const changeItem = (index, patch) =>
    change({ items: form.items.map((item, i) => (i === index ? { ...item, ...patch } : item)) })

  const save = async (e) => {
    e.preventDefault()
    setBusy(true)
    setMessage(null)
    setFieldErrors({})
    try {
      const result = await doctorPanelApi.saveRecord(appointment.id, {
        complaints: orNull(form.complaints),
        diagnosis: form.diagnosis,
        icd10Code: form.icd10Code.trim().toUpperCase(),
        recommendations: orNull(form.recommendations),
        // To'liq bo'sh qoldirilgan qatorlar yuborilmaydi
        items: form.items
          .filter((i) => Object.values(i).some((v) => v.trim()))
          .map((i) => ({
            drugName: i.drugName, dosage: orNull(i.dosage), frequency: orNull(i.frequency), duration: orNull(i.duration), note: orNull(i.note),
            // Ikkalasi to'ldirilsa, bemorga dori ichish eslatmasi yoqiladi
            timesPerDay: i.timesPerDay && i.days ? Number(i.timesPerDay) : null,
            days: i.timesPerDay && i.days ? Number(i.days) : null,
            stockItemId: i.stockItemId ? Number(i.stockItemId) : null,
            quantity: i.stockItemId && i.quantity ? Number(i.quantity) : null,
          })),
        amendReason: meta.locked ? orNull(amendReason) : null,
      })
      setMeta({ locked: result.locked, freeEditUntil: result.freeEditUntil, amendments: result.amendments })
      setAmendReason('')
      setRevisions(null)
      setSaved(true)
      setMessage({ tone: 'success', text: 'Tibbiy yozuv saqlandi. Bemor uni o\'z kabinetida ko\'radi.' })
      onSaved()
    } catch (err) {
      setFieldErrors(err.fieldErrors ?? {})
      setMessage({ tone: 'error', text: err.message })
    } finally {
      setBusy(false)
    }
  }

  const showRevisions = async () => {
    try {
      setRevisions(await doctorPanelApi.recordRevisions(appointment.id))
    } catch (err) {
      setMessage({ tone: 'error', text: err.message })
    }
  }

  const downloadPdf = async () => {
    setMessage(null)
    try {
      await doctorPanelApi.recordPdf(appointment.id)
    } catch (err) {
      setMessage({ tone: 'error', text: err.message })
    }
  }

  return (
    <Modal
      title={`Tibbiy karta: ${appointment.patientName}`}
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            Yopish
          </button>
          {saved && (
            <button type="button" className="btn btn-ghost" onClick={downloadPdf}>
              PDF yuklab olish
            </button>
          )}
          <button type="submit" form="record-form" className="btn btn-primary" disabled={busy || !form || saved}>
            {busy ? 'Saqlanmoqda' : saved ? 'Saqlangan' : meta.locked ? 'Tuzatishni saqlash' : 'Saqlash'}
          </button>
        </>
      }
    >
      <Alert>{loadError?.message}</Alert>
      {loading || !form ? (
        !loadError && <Loading />
      ) : (
        <form id="record-form" className="stack" onSubmit={save} noValidate>
          <p className="muted">
            {formatDateTime(appointment.startAt)}
            {appointment.serviceName && `, ${appointment.serviceName}`}
          </p>

          <TemplateBar form={form} onApply={(patch) => change(patch)} />

          <Field label="Shikoyatlar" name="complaints" as="textarea" rows={2} maxLength={2000} value={form.complaints}
            onChange={onChange} error={fieldErrors.complaints} />
          <Field label="Tashxis" name="diagnosis" as="textarea" rows={2} maxLength={2000} value={form.diagnosis}
            onChange={onChange} error={fieldErrors.diagnosis} />
          <Icd10Field
            value={form.icd10Code}
            error={fieldErrors.icd10Code}
            onChange={(code) => change({ icd10Code: code })}
            onPick={(c) => change({ icd10Code: c.code, diagnosis: form.diagnosis.trim() ? form.diagnosis : c.name })}
          />
          <Field label="Tavsiyalar" name="recommendations" as="textarea" rows={3} maxLength={4000}
            value={form.recommendations} onChange={onChange} error={fieldErrors.recommendations} />

          <fieldset className="rx">
            <legend>Retsept</legend>
            <datalist id="stock-drugs">{drugs.map((d) => <option key={d.id} value={d.name} />)}</datalist>
            {form.items.length === 0 && <p className="muted small">Dori yozilmagan.</p>}
            {form.items.map((item, i) => (
              <div key={i} className="rx-item">
                <div className="rx-item-head">
                  <span className="rx-num">{i + 1}</span>
                  <button type="button" className="btn btn-ghost btn-sm" onClick={() => change({ items: form.items.filter((_, j) => j !== i) })}>
                    Olib tashlash
                  </button>
                </div>
                <div className="form-grid">
                  <Field label="Dori nomi" id={`drug-${i}`} value={item.drugName} maxLength={150} className="span-2"
                    list="stock-drugs" autoComplete="off" onChange={(e) => pickDrug(i, e.target.value)} error={fieldErrors[`items[${i}].drugName`]} />
                  <Field label="Doza" id={`dose-${i}`} placeholder="500 mg" value={item.dosage} maxLength={100}
                    onChange={(e) => changeItem(i, { dosage: e.target.value })} />
                  <Field label="Muddat" id={`dur-${i}`} placeholder="7 kun" value={item.duration} maxLength={100}
                    onChange={(e) => changeItem(i, { duration: e.target.value })} />
                  <Field label="Qabul qilish tartibi" id={`freq-${i}`} placeholder="Kuniga 2 mahal, ovqatdan keyin"
                    value={item.frequency} maxLength={100} className="span-2"
                    onChange={(e) => changeItem(i, { frequency: e.target.value })} />
                  <Field label="Eslatma: kuniga necha mahal" id={`tpd-${i}`} as="select" value={item.timesPerDay}
                    onChange={(e) => changeItem(i, { timesPerDay: e.target.value })}>
                    <option value="">Eslatmasiz</option>
                    {[1, 2, 3, 4, 5, 6].map((n) => <option key={n} value={n}>{n} mahal</option>)}
                  </Field>
                  <Field label="Eslatma: necha kun" id={`days-${i}`} type="number" min="1" max="365" value={item.days}
                    disabled={!item.timesPerDay} onChange={(e) => changeItem(i, { days: e.target.value })}
                    hint={item.timesPerDay ? "Bemorga Telegram orqali ichish vaqti eslatiladi" : undefined} />
                  {item.stockItemId && stockOf(item.stockItemId) && (
                    <Field label={`Klinika beradi: miqdor (${stockOf(item.stockItemId).unit})`} id={`qty-${i}`} type="number" min="0.01" step="any"
                      className="span-2" value={item.quantity} onChange={(e) => changeItem(i, { quantity: e.target.value })}
                      error={fieldErrors[`items[${i}].quantity`]}
                      placeholder={item.timesPerDay && item.days ? String(Number(item.timesPerDay) * Number(item.days)) : '1'}
                      hint={`Omborda ${Number(stockOf(item.stockItemId).available)} ${stockOf(item.stockItemId).unit} bor. Saqlaganda ombordan avtomatik beriladi. Bo'sh qoldirsangiz: kuniga × kun (yoki 1).`} />
                  )}
                </div>
              </div>
            ))}
            <button type="button" className="btn btn-ghost btn-sm" disabled={form.items.length >= 20}
              onClick={() => change({ items: [...form.items, emptyItem()] })}>
              Dori qo'shish
            </button>
          </fieldset>

          {meta.locked ? (
            <div className="amend-box">
              <p>
                <strong>Karta yopilgan.</strong> Yozuv yaratilganidan 24 soat o'tdi, endi uni faqat sababini ko'rsatib
                tuzatish mumkin. Avvalgi holati tarixda saqlanadi, bemor tuzatish kiritilganini ko'radi.
              </p>
              {!saved && (
                <Field label="Tuzatish sababi" name="amendReason" as="textarea" rows={2} maxLength={500}
                  placeholder="Masalan: tahlil natijasi bo'yicha tashxis aniqlashtirildi"
                  value={amendReason} onChange={(e) => { setAmendReason(e.target.value); setMessage(null) }} />
              )}
            </div>
          ) : meta.freeEditUntil && (
            <p className="muted small">
              Yozuvni {formatDateTime(meta.freeEditUntil)} gacha erkin tahrirlash mumkin. Keyin tuzatish uchun sabab yozish kerak bo'ladi.
            </p>
          )}

          {meta.amendments.length > 0 && (
            <div className="amend-history">
              <p className="field-label">Tuzatishlar tarixi</p>
              {revisions === null ? (
                <>
                  <ul className="amendments">
                    {meta.amendments.map((a, i) => (
                      <li key={i}>{formatDateTime(a.createdAt)}, {a.editedByName}: {a.reason}</li>
                    ))}
                  </ul>
                  <button type="button" className="btn btn-ghost btn-sm" onClick={showRevisions}>
                    Avvalgi holatlarni ko'rish
                  </button>
                </>
              ) : (
                <ul className="amendments">
                  {revisions.map((r) => (
                    <li key={r.id}>
                      {formatDateTime(r.createdAt)}, {r.editedByName}: {r.reason}
                      {r.before && (
                        <div className="revision-before">
                          <span className="muted small">Tuzatishdan oldin:</span>
                          <div>Tashxis: {r.before.diagnosis ?? '—'}{r.before.icd10Code && ` (${r.before.icd10Code})`}</div>
                          {r.before.complaints && <div>Shikoyatlar: {r.before.complaints}</div>}
                          {r.before.recommendations && <div>Tavsiyalar: {r.before.recommendations}</div>}
                          {r.before.items?.length > 0 && (
                            <div>Retsept: {r.before.items.map((i) => [i.drugName, i.dosage].filter(Boolean).join(' ')).join('; ')}</div>
                          )}
                        </div>
                      )}
                    </li>
                  ))}
                </ul>
              )}
            </div>
          )}

          {message && <Alert tone={message.tone}>{message.text}</Alert>}
        </form>
      )}
    </Modal>
  )
}

/** XKT-10 kodi: kod yoki kasallik nomi yozilsa, ma'lumotnomadan mos variantlar chiqadi. */
function Icd10Field({ value, error, onChange, onPick }) {
  const [options, setOptions] = useState([])
  const [open, setOpen] = useState(false)

  useEffect(() => {
    const q = value.trim()
    if (!open || q.length < 2) {
      setOptions([])
      return
    }
    let cancelled = false
    const timer = setTimeout(() => {
      doctorPanelApi.icd10(q).then((list) => !cancelled && setOptions(list)).catch(() => {})
    }, 250)
    return () => {
      cancelled = true
      clearTimeout(timer)
    }
  }, [value, open])

  return (
    <div className="icd-field">
      <Field label="XKT-10 kodi" name="icd10Code" value={value} error={error} autoComplete="off"
        placeholder="Kod yoki kasallik nomini yozing: I10, gipertenziya"
        hint="Ixtiyoriy. Ro'yxatdan tanlang yoki kodni o'zingiz yozing"
        onChange={(e) => { setOpen(true); onChange(e.target.value) }} />
      {open && options.length > 0 && (
        <ul className="pick-list">
          {options.map((c) => (
            <li key={c.code}>
              <button type="button" className="icd-option" onClick={() => { setOpen(false); onPick(c) }}>
                <strong>{c.code}</strong>
                <span>{c.name}</span>
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
