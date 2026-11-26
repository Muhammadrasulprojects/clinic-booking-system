import { useState } from 'react'
import { stockApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useAuth } from '../../auth/AuthContext.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Modal from '../../components/Modal.jsx'
import Field from '../../components/Field.jsx'
import { formatDate, formatMoney } from '../../utils/format.js'
import { t } from '../../i18n/index.js'
import { KINDS, qty } from './stockLabels.js'

/** Ombor oynalari: mahsulot, kirim, berish, partiyalar (hisobdan chiqarish, inventarizatsiya). */

function useSubmit(action, onDone) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const [fieldErrors, setFieldErrors] = useState({})
  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    setFieldErrors({})
    try {
      const msg = await action()
      onDone(msg)
    } catch (err) {
      setError(err.message)
      setFieldErrors(err.fieldErrors ?? {})
      setBusy(false)
    }
  }
  return { busy, error, fieldErrors, submit }
}

export function ItemDialog({ item, onClose, onDone }) {
  const [f, setF] = useState({
    name: item?.name ?? '', kind: item?.kind ?? 'DRUG', unit: item?.unit ?? 'dona',
    minQuantity: item ? String(Number(item.minQuantity)) : '0', active: item?.active ?? true,
    price: item?.price != null ? String(Number(item.price)) : '',
  })
  const { busy, error, fieldErrors, submit } = useSubmit(async () => {
    const body = { name: f.name.trim(), kind: f.kind, unit: f.unit.trim(), minQuantity: Number(f.minQuantity || 0), active: f.active,
      price: f.price === '' ? null : Number(f.price) }
    if (item) await stockApi.updateItem(item.id, body)
    else await stockApi.createItem(body)
    return item ? t("{0}: saqlandi", { 0: body.name }) : t("{0} omborga qo'shildi. Endi kirim qiling.", { 0: body.name })
  }, onDone)
  const on = (e) => setF({ ...f, [e.target.name]: e.target.value })

  return (
    <Modal title={item ? t("Mahsulotni tahrirlash") : t("Yangi mahsulot")} onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <Alert>{error}</Alert>
        <Field label={t("Nomi")} name="name" value={f.name} onChange={on} error={fieldErrors.name} maxLength={150} required />
        <div className="form-row">
          <Field label={t("Turi")} name="kind" as="select" value={f.kind} onChange={on}>
            {Object.entries(KINDS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </Field>
          <Field label={t("O'lchov birligi")} name="unit" value={f.unit} onChange={on} error={fieldErrors.unit} maxLength={20} required hint={t("dona, ml, quti...")} />
        </div>
        <Field label={t("Sotish narxi, 1 {0} uchun (so'm)", { 0: f.unit || t('dona') })} name="price" type="number" min="0" step="any"
          value={f.price} onChange={on} error={fieldErrors.price} hint={t("Bemorga beriladigan narx. Bo'sh qoldirish mumkin (masalan, ichki sarf materiali).")} />
        <Field label={t("Minimal qoldiq")} name="minQuantity" type="number" min="0" step="any" value={f.minQuantity} onChange={on}
          hint={t("Mavjud miqdor shundan oshmasa, 'Kam qoldi' ogohlantirishi chiqadi. 0 — ogohlantirmaslik.")} />
        {item && (
          <label className="checkbox">
            <input type="checkbox" checked={f.active} onChange={(e) => setF({ ...f, active: e.target.checked })} />{' '}{t("Faol (kirim va berishda ko'rinadi)")}
          </label>
        )}
        <div><button type="submit" className="btn btn-primary" disabled={busy}>{busy ? t("Saqlanmoqda") : t("Saqlash")}</button></div>
      </form>
    </Modal>
  )
}

export function ReceiveDialog({ item, initialQty, onClose, onDone }) {
  const [f, setF] = useState({ quantity: initialQty ? String(initialQty) : '', batchNo: '', expiresOn: '', unitCost: '', supplier: localStorage.getItem('klinika.lastSupplier') ?? '' })
  const { busy, error, fieldErrors, submit } = useSubmit(async () => {
    await stockApi.receive(item.id, {
      quantity: Number(f.quantity), batchNo: f.batchNo.trim() || null,
      expiresOn: f.expiresOn || null, supplier: f.supplier.trim() || null,
      unitCost: f.unitCost === '' ? null : Number(f.unitCost),
    })
    try { localStorage.setItem('klinika.lastSupplier', f.supplier.trim()) } catch { /* ixtiyoriy */ }
    return t("{0}: {1} {2} kirim qilindi", { 0: item.name, 1: f.quantity, 2: item.unit })
  }, onDone)
  const on = (e) => setF({ ...f, [e.target.name]: e.target.value })

  return (
    <Modal title={t("Kirim: {0}", { 0: item.name })} onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <Alert>{error}</Alert>
        <Field label={t("Miqdor ({0})", { 0: item.unit })} name="quantity" type="number" min="0.01" step="any" value={f.quantity} onChange={on} error={fieldErrors.quantity} required />
        <div className="form-row">
          <Field label={t("Partiya raqami")} name="batchNo" value={f.batchNo} onChange={on} maxLength={60} />
          <Field label={t("Yaroqlilik muddati")} name="expiresOn" type="date" value={f.expiresOn} onChange={on}
            hint={t("Bo'sh — muddatsiz")} />
        </div>
        <div className="form-row">
          <Field label={t("Kirim narxi, 1 {0} uchun (so'm)", { 0: item.unit })} name="unitCost" type="number" min="0" step="any"
            value={f.unitCost} onChange={on} error={fieldErrors.unitCost} hint={t("Ombordagi tovar qiymatini hisoblash uchun")} />
          <Field label={t("Yetkazib beruvchi")} name="supplier" value={f.supplier} onChange={on} maxLength={150} />
        </div>
        {f.unitCost !== '' && f.quantity && (
          <p className="muted small">{t("Jami: {0}", { 0: formatMoney(Number(f.unitCost) * Number(f.quantity)) })}</p>
        )}
        <div><button type="submit" className="btn btn-primary" disabled={busy || !f.quantity}>{busy ? t("Saqlanmoqda") : t("Kirim qilish")}</button></div>
      </form>
    </Modal>
  )
}

export function DispenseDialog({ item, onClose, onDone }) {
  const [f, setF] = useState({ quantity: '', note: '' })
  const { busy, error, fieldErrors, submit } = useSubmit(async () => {
    await stockApi.dispense({ itemId: item.id, quantity: Number(f.quantity), note: f.note.trim() || null })
    return t("{0}: {1} {2} berildi", { 0: item.name, 1: f.quantity, 2: item.unit })
  }, onDone)
  const on = (e) => setF({ ...f, [e.target.name]: e.target.value })

  return (
    <Modal title={t("Berish: {0}", { 0: item.name })} onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <Alert>{error}</Alert>
        <p className="muted small">{t("Mavjud:")}{' '}<strong>{qty(item.available)} {item.unit}</strong>{t(". Avval muddati yaqin partiyadan beriladi; muddati o'tgan partiyadan berilmaydi.")}</p>
        <Field label={t("Miqdor ({0})", { 0: item.unit })} name="quantity" type="number" min="0.01" step="any" value={f.quantity} onChange={on} error={fieldErrors.quantity} required />
        <Field label={t("Izoh")} name="note" value={f.note} onChange={on} maxLength={200} hint={t("Masalan: bemor ismi yoki protsedura")} />
        <div><button type="submit" className="btn btn-primary" disabled={busy || !f.quantity}>{busy ? t("Saqlanmoqda") : t("Berish")}</button></div>
      </form>
    </Modal>
  )
}

export function BatchesDialog({ item, onClose, onChanged }) {
  const { user } = useAuth()
  const canEdit = user?.role === 'ADMIN' || user?.role === 'RECEPTIONIST'
  const { data, error, loading, reload } = useLoad(() => stockApi.batches(item.id), [item.id])
  const [editing, setEditing] = useState(null) // { batch, mode: 'writeOff' | 'adjust' }
  const [actionError, setActionError] = useState(null)

  const done = () => { setEditing(null); reload(); onChanged() }

  return (
    <Modal title={t("Partiyalar: {0}", { 0: item.name })} onClose={onClose}>
      <div className="stack">
        <Alert>{error?.message || actionError}</Alert>
        {loading && !data ? <Loading /> : data?.length === 0 ? <EmptyState title={t("Kirim hali yo'q")} /> : data && (
          <div className="table-wrap">
            <table className="table">
              <thead><tr><th>{t("Partiya")}</th><th>{t("Muddat")}</th><th className="num">{t("Qoldi / kirim")}</th>{canEdit && <th />}</tr></thead>
              <tbody>
                {data.map((b) => (
                  <tr key={b.id}>
                    <td>{b.batchNo || `#${b.id}`}<div className="muted small">{formatDate(b.receivedAt)}{b.supplier && `, ${b.supplier}`}{b.unitCost != null && `, ${t("kirim {0}", { 0: formatMoney(b.unitCost) })}`}</div></td>
                    <td>
                      {b.expiresOn ? formatDate(b.expiresOn) : '—'}
                      {b.expired && <span className="badge badge-danger refund-badge">{t("O'tgan")}</span>}
                      {b.expiringSoon && <span className="badge badge-pending refund-badge">{t("Yaqin")}</span>}
                    </td>
                    <td className="num">{qty(b.quantityLeft)} / {qty(b.quantityIn)} {b.unit}</td>
                    {canEdit && (
                      <td>
                        {Number(b.quantityLeft) > 0 && (
                          <div className="row-actions">
                            <button type="button" className="btn btn-ghost btn-sm" onClick={() => { setActionError(null); setEditing({ batch: b, mode: 'writeOff' }) }}>{t("Chiqarish")}</button>
                            <button type="button" className="btn btn-ghost btn-sm" onClick={() => { setActionError(null); setEditing({ batch: b, mode: 'adjust' }) }}>{t("Sanash")}</button>
                          </div>
                        )}
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {editing && <BatchAction {...editing} onCancel={() => setEditing(null)} onDone={done} onError={setActionError} />}
      </div>
    </Modal>
  )
}

function BatchAction({ batch, mode, onCancel, onDone, onError }) {
  const isWriteOff = mode === 'writeOff'
  const [value, setValue] = useState(isWriteOff ? String(Number(batch.quantityLeft)) : String(Number(batch.quantityLeft)))
  const [reason, setReason] = useState(batch.expired && isWriteOff ? t("Muddati o'tgan") : '')
  const [busy, setBusy] = useState(false)

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    onError(null)
    try {
      if (isWriteOff) await stockApi.writeOff(batch.id, { quantity: Number(value), reason: reason.trim() })
      else await stockApi.adjust(batch.id, { quantityLeft: Number(value), reason: reason.trim() })
      onDone()
    } catch (err) {
      onError(err.message)
      setBusy(false)
    }
  }

  return (
    <form className="pay-form" onSubmit={submit}>
      <strong>{isWriteOff ? t("Hisobdan chiqarish") : t("Inventarizatsiya: haqiqiy qoldiq")}</strong>
      <Field label={isWriteOff ? t("Chiqariladigan miqdor ({0})", { 0: batch.unit }) : t("Sanalgan qoldiq ({0})", { 0: batch.unit })} name="value" type="number"
        min={isWriteOff ? '0.01' : '0'} step="any" value={value} onChange={(e) => setValue(e.target.value)} required />
      <Field label={t("Sabab")} name="reason" value={reason} onChange={(e) => setReason(e.target.value)} maxLength={200} required
        hint={isWriteOff ? t("Masalan: muddati o'tgan, singan") : t("Masalan: inventarizatsiyada kam chiqdi")} />
      <div className="row-actions">
        <button type="submit" className="btn btn-primary btn-sm" disabled={busy || value === '' || !reason.trim()}>{busy ? t("Saqlanmoqda") : t("Saqlash")}</button>
        <button type="button" className="btn btn-ghost btn-sm" onClick={onCancel}>{t("Bekor qilish")}</button>
      </div>
    </form>
  )
}
