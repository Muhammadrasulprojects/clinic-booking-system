import { useEffect, useState } from 'react'
import { stockApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useAuth } from '../../auth/AuthContext.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Modal from '../../components/Modal.jsx'
import Field from '../../components/Field.jsx'
import { formatDate, formatDateTime } from '../../utils/format.js'

const KINDS = { DRUG: 'Dori', SUPPLY: 'Sarf materiali' }
const MOVEMENT = { RECEIPT: 'Kirim', DISPENSE: 'Berildi', WRITE_OFF: 'Hisobdan chiqarildi', ADJUST: 'Inventarizatsiya' }

const qty = (v) => String(Number(v)) // 10.00 -> "10"

/** Ombor: dori va sarf materiallari qoldig'i, kirim, berish, yaroqlilik muddati va "kam qoldi" ogohlantirishi. */
export default function StockPage() {
  const [tab, setTab] = useState('items')
  const [notice, setNotice] = useState(null)
  const [dialog, setDialog] = useState(null) // { type, item }
  const [query, setQuery] = useState('')
  const [filter, setFilter] = useState('all') // all | low | expiring | inactive
  const items = useLoad(() => stockApi.items(false), [])
  const alerts = useLoad(() => stockApi.alerts(), [])
  const pending = useLoad(() => stockApi.pending().catch(() => []), [])
  const reorder = useLoad(() => stockApi.reorder().catch(() => []), [])

  // Registrator oynasi ochiq tursa, yangi retseptlar o'zi ko'rinadi
  useEffect(() => {
    const timer = setInterval(() => pending.reload(), 30000)
    return () => clearInterval(timer)
  }, [pending.reload])

  const refresh = (msg) => {
    setDialog(null)
    if (msg) setNotice(msg)
    items.reload()
    alerts.reload()
    pending.reload()
    reorder.reload()
  }

  const expiringIds = new Set((alerts.data?.expiring ?? []).map((b) => b.itemId))
  const needle = query.trim().toLowerCase()
  const shown = (items.data ?? []).filter((i) =>
    (!needle || i.name.toLowerCase().includes(needle)) &&
    (filter === 'all' ? i.active : filter === 'low' ? i.active && i.low : filter === 'expiring' ? expiringIds.has(i.id) : !i.active))
  const pendingCount = pending.data?.length ?? 0

  return (
    <div className="container page">
      <div className="page-head">
        <h1>Ombor</h1>
        <button type="button" className="btn btn-primary" onClick={() => setDialog({ type: 'item' })}>Yangi mahsulot</button>
      </div>
      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
      <Alert>{items.error?.message || alerts.error?.message}</Alert>

      {alerts.data && (alerts.data.low.length > 0 || alerts.data.expiring.length > 0) && (
        <div className="stock-alerts">
          {alerts.data.low.length > 0 && (
            <div className="alert alert-info">
              <span><strong>Kam qolgan:</strong> {alerts.data.low.map((i) => `${i.name} (${qty(i.available)} ${i.unit})`).join(', ')}</span>
            </div>
          )}
          {alerts.data.expiring.length > 0 && (
            <div className="alert alert-error">
              <span>
                <strong>Muddati o'tgan yoki yaqin:</strong>{' '}
                {alerts.data.expiring.map((b) => `${b.itemName} ${b.batchNo ? `(${b.batchNo}) ` : ''}— ${formatDate(b.expiresOn)}${b.expired ? ', muddati o\'tgan' : ''}`).join('; ')}
              </span>
            </div>
          )}
        </div>
      )}

      <div className="tabs" role="tablist">
        <button type="button" role="tab" aria-selected={tab === 'items'} className={`tab${tab === 'items' ? ' is-active' : ''}`} onClick={() => setTab('items')}>Qoldiq</button>
        <button type="button" role="tab" aria-selected={tab === 'pending'} className={`tab${tab === 'pending' ? ' is-active' : ''}`} onClick={() => setTab('pending')}>
          Berish navbati{pendingCount > 0 && <span className="unread-dot" aria-label="berilmagan retseptlar">{pendingCount}</span>}
        </button>
        <button type="button" role="tab" aria-selected={tab === 'reorder'} className={`tab${tab === 'reorder' ? ' is-active' : ''}`} onClick={() => setTab('reorder')}>Buyurtma ro'yxati</button>
        <button type="button" role="tab" aria-selected={tab === 'history'} className={`tab${tab === 'history' ? ' is-active' : ''}`} onClick={() => setTab('history')}>Tarix</button>
      </div>

      {tab === 'items' && (
        <>
        <div className="stock-toolbar">
          <input type="search" className="input" placeholder="Mahsulot qidirish" aria-label="Mahsulot qidirish" value={query} onChange={(e) => setQuery(e.target.value)} />
          <div className="chips" role="group" aria-label="Filtr">
            {[['all', 'Barchasi'], ['low', 'Kam qolgan'], ['expiring', 'Muddati yaqin'], ['inactive', 'Faol emas']].map(([k, label]) => (
              <button key={k} type="button" className={`chip${filter === k ? ' is-active' : ''}`} aria-pressed={filter === k} onClick={() => setFilter(k)}>{label}</button>
            ))}
          </div>
        </div>
        {items.loading && !items.data ? <Loading /> : items.data?.length === 0 ? (
          <EmptyState title="Ombor bo'sh">"Yangi mahsulot" tugmasi bilan dori yoki sarf materialini qo'shing, keyin kirim qiling.</EmptyState>
        ) : items.data && (
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr><th>Mahsulot</th><th className="num">Mavjud</th><th>Eng yaqin muddat</th><th>Holat</th><th>Amallar</th></tr>
              </thead>
              <tbody>
                {shown.map((i) => (
                  <tr key={i.id} className={i.active ? '' : 'row-muted'}>
                    <td>{i.name}<div className="muted small">{KINDS[i.kind]}{!i.active && ', faol emas'}</div></td>
                    <td className="num">
                      <strong>{qty(i.available)}</strong> {i.unit}
                      {Number(i.total) !== Number(i.available) && <div className="muted small">muddati o'tgani bilan {qty(i.total)}</div>}
                    </td>
                    <td>{i.nearestExpiry ? formatDate(i.nearestExpiry) : '—'}</td>
                    <td>{i.low ? <span className="badge badge-danger">Kam qoldi</span> : <span className="badge badge-confirmed">Yetarli</span>}</td>
                    <td>
                      <div className="row-actions">
                        {i.active && <button type="button" className="btn btn-ghost btn-sm" onClick={() => setDialog({ type: 'receive', item: i })}>Kirim</button>}
                        {i.active && <button type="button" className="btn btn-ghost btn-sm" onClick={() => setDialog({ type: 'dispense', item: i })}>Berish</button>}
                        <button type="button" className="btn btn-ghost btn-sm" onClick={() => setDialog({ type: 'batches', item: i })}>Partiyalar</button>
                        <button type="button" className="btn btn-ghost btn-sm" onClick={() => setDialog({ type: 'item', item: i })}>Tahrirlash</button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {items.data && shown.length === 0 && items.data.length > 0 && <p className="muted">Hech narsa topilmadi.</p>}
        </>
      )}
      {tab === 'pending' && <PendingTab data={pending} onDone={refresh} />}
      {tab === 'reorder' && <ReorderTab data={reorder} items={items.data ?? []} onReceive={(item, qty) => setDialog({ type: 'receive', item, qty })} />}
      {tab === 'history' && <History />}


      {dialog?.type === 'item' && <ItemDialog item={dialog.item} onClose={() => setDialog(null)} onDone={refresh} />}
      {dialog?.type === 'receive' && <ReceiveDialog item={dialog.item} initialQty={dialog.qty} onClose={() => setDialog(null)} onDone={refresh} />}
      {dialog?.type === 'dispense' && <DispenseDialog item={dialog.item} onClose={() => setDialog(null)} onDone={refresh} />}
      {dialog?.type === 'batches' && <BatchesDialog item={dialog.item} onClose={() => setDialog(null)} onChanged={() => { items.reload(); alerts.reload() }} />}
    </div>
  )
}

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

function ItemDialog({ item, onClose, onDone }) {
  const [f, setF] = useState({
    name: item?.name ?? '', kind: item?.kind ?? 'DRUG', unit: item?.unit ?? 'dona',
    minQuantity: item ? String(Number(item.minQuantity)) : '0', active: item?.active ?? true,
  })
  const { busy, error, fieldErrors, submit } = useSubmit(async () => {
    const body = { name: f.name.trim(), kind: f.kind, unit: f.unit.trim(), minQuantity: Number(f.minQuantity || 0), active: f.active }
    if (item) await stockApi.updateItem(item.id, body)
    else await stockApi.createItem(body)
    return item ? `${body.name}: saqlandi` : `${body.name} omborga qo'shildi. Endi kirim qiling.`
  }, onDone)
  const on = (e) => setF({ ...f, [e.target.name]: e.target.value })

  return (
    <Modal title={item ? 'Mahsulotni tahrirlash' : 'Yangi mahsulot'} onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <Alert>{error}</Alert>
        <Field label="Nomi" name="name" value={f.name} onChange={on} error={fieldErrors.name} maxLength={150} required />
        <div className="form-row">
          <Field label="Turi" name="kind" as="select" value={f.kind} onChange={on}>
            {Object.entries(KINDS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </Field>
          <Field label="O'lchov birligi" name="unit" value={f.unit} onChange={on} error={fieldErrors.unit} maxLength={20} required hint="dona, ml, quti..." />
        </div>
        <Field label="Minimal qoldiq" name="minQuantity" type="number" min="0" step="any" value={f.minQuantity} onChange={on}
          hint="Mavjud miqdor shundan oshmasa, 'Kam qoldi' ogohlantirishi chiqadi. 0 — ogohlantirmaslik." />
        {item && (
          <label className="checkbox">
            <input type="checkbox" checked={f.active} onChange={(e) => setF({ ...f, active: e.target.checked })} /> Faol (kirim va berishda ko'rinadi)
          </label>
        )}
        <div><button type="submit" className="btn btn-primary" disabled={busy}>{busy ? 'Saqlanmoqda' : 'Saqlash'}</button></div>
      </form>
    </Modal>
  )
}

function ReceiveDialog({ item, initialQty, onClose, onDone }) {
  const [f, setF] = useState({ quantity: initialQty ? String(initialQty) : '', batchNo: '', expiresOn: '', supplier: localStorage.getItem('klinika.lastSupplier') ?? '' })
  const { busy, error, fieldErrors, submit } = useSubmit(async () => {
    await stockApi.receive(item.id, {
      quantity: Number(f.quantity), batchNo: f.batchNo.trim() || null,
      expiresOn: f.expiresOn || null, supplier: f.supplier.trim() || null,
    })
    try { localStorage.setItem('klinika.lastSupplier', f.supplier.trim()) } catch { /* ixtiyoriy */ }
    return `${item.name}: ${f.quantity} ${item.unit} kirim qilindi`
  }, onDone)
  const on = (e) => setF({ ...f, [e.target.name]: e.target.value })

  return (
    <Modal title={`Kirim: ${item.name}`} onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <Alert>{error}</Alert>
        <Field label={`Miqdor (${item.unit})`} name="quantity" type="number" min="0.01" step="any" value={f.quantity} onChange={on} error={fieldErrors.quantity} required />
        <div className="form-row">
          <Field label="Partiya raqami" name="batchNo" value={f.batchNo} onChange={on} maxLength={60} />
          <Field label="Yaroqlilik muddati" name="expiresOn" type="date" value={f.expiresOn} onChange={on}
            hint="Bo'sh — muddatsiz" />
        </div>
        <Field label="Yetkazib beruvchi" name="supplier" value={f.supplier} onChange={on} maxLength={150} />
        <div><button type="submit" className="btn btn-primary" disabled={busy || !f.quantity}>{busy ? 'Saqlanmoqda' : 'Kirim qilish'}</button></div>
      </form>
    </Modal>
  )
}

function DispenseDialog({ item, onClose, onDone }) {
  const [f, setF] = useState({ quantity: '', note: '' })
  const { busy, error, fieldErrors, submit } = useSubmit(async () => {
    await stockApi.dispense({ itemId: item.id, quantity: Number(f.quantity), note: f.note.trim() || null })
    return `${item.name}: ${f.quantity} ${item.unit} berildi`
  }, onDone)
  const on = (e) => setF({ ...f, [e.target.name]: e.target.value })

  return (
    <Modal title={`Berish: ${item.name}`} onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <Alert>{error}</Alert>
        <p className="muted small">Mavjud: <strong>{qty(item.available)} {item.unit}</strong>. Avval muddati yaqin partiyadan beriladi; muddati o'tgan partiyadan berilmaydi.</p>
        <Field label={`Miqdor (${item.unit})`} name="quantity" type="number" min="0.01" step="any" value={f.quantity} onChange={on} error={fieldErrors.quantity} required />
        <Field label="Izoh" name="note" value={f.note} onChange={on} maxLength={200} hint="Masalan: bemor ismi yoki protsedura" />
        <div><button type="submit" className="btn btn-primary" disabled={busy || !f.quantity}>{busy ? 'Saqlanmoqda' : 'Berish'}</button></div>
      </form>
    </Modal>
  )
}

function BatchesDialog({ item, onClose, onChanged }) {
  const { user } = useAuth()
  const canEdit = user?.role === 'ADMIN' || user?.role === 'RECEPTIONIST'
  const { data, error, loading, reload } = useLoad(() => stockApi.batches(item.id), [item.id])
  const [editing, setEditing] = useState(null) // { batch, mode: 'writeOff' | 'adjust' }
  const [actionError, setActionError] = useState(null)

  const done = () => { setEditing(null); reload(); onChanged() }

  return (
    <Modal title={`Partiyalar: ${item.name}`} onClose={onClose}>
      <div className="stack">
        <Alert>{error?.message || actionError}</Alert>
        {loading && !data ? <Loading /> : data?.length === 0 ? <EmptyState title="Kirim hali yo'q" /> : data && (
          <div className="table-wrap">
            <table className="table">
              <thead><tr><th>Partiya</th><th>Muddat</th><th className="num">Qoldi / kirim</th>{canEdit && <th />}</tr></thead>
              <tbody>
                {data.map((b) => (
                  <tr key={b.id}>
                    <td>{b.batchNo || `#${b.id}`}<div className="muted small">{formatDate(b.receivedAt)}{b.supplier && `, ${b.supplier}`}</div></td>
                    <td>
                      {b.expiresOn ? formatDate(b.expiresOn) : '—'}
                      {b.expired && <span className="badge badge-danger refund-badge">O'tgan</span>}
                      {b.expiringSoon && <span className="badge badge-pending refund-badge">Yaqin</span>}
                    </td>
                    <td className="num">{qty(b.quantityLeft)} / {qty(b.quantityIn)} {b.unit}</td>
                    {canEdit && (
                      <td>
                        {Number(b.quantityLeft) > 0 && (
                          <div className="row-actions">
                            <button type="button" className="btn btn-ghost btn-sm" onClick={() => { setActionError(null); setEditing({ batch: b, mode: 'writeOff' }) }}>Chiqarish</button>
                            <button type="button" className="btn btn-ghost btn-sm" onClick={() => { setActionError(null); setEditing({ batch: b, mode: 'adjust' }) }}>Sanash</button>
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
  const [reason, setReason] = useState(batch.expired && isWriteOff ? "Muddati o'tgan" : '')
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
      <strong>{isWriteOff ? 'Hisobdan chiqarish' : 'Inventarizatsiya: haqiqiy qoldiq'}</strong>
      <Field label={isWriteOff ? `Chiqariladigan miqdor (${batch.unit})` : `Sanalgan qoldiq (${batch.unit})`} name="value" type="number"
        min={isWriteOff ? '0.01' : '0'} step="any" value={value} onChange={(e) => setValue(e.target.value)} required />
      <Field label="Sabab" name="reason" value={reason} onChange={(e) => setReason(e.target.value)} maxLength={200} required
        hint={isWriteOff ? "Masalan: muddati o'tgan, singan" : 'Masalan: inventarizatsiyada kam chiqdi'} />
      <div className="row-actions">
        <button type="submit" className="btn btn-primary btn-sm" disabled={busy || value === '' || !reason.trim()}>{busy ? 'Saqlanmoqda' : 'Saqlash'}</button>
        <button type="button" className="btn btn-ghost btn-sm" onClick={onCancel}>Bekor qilish</button>
      </div>
    </form>
  )
}

function History() {
  const { data, error, loading } = useLoad(() => stockApi.movements(null, 100), [])
  return (
    <>
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : data?.length === 0 ? <EmptyState title="Harakatlar hali yo'q" /> : data && (
        <div className="table-wrap">
          <table className="table">
            <thead><tr><th>Vaqt</th><th>Mahsulot</th><th>Amal</th><th className="num">Miqdor</th><th>Kim</th></tr></thead>
            <tbody>
              {data.map((m) => (
                <tr key={m.id}>
                  <td>{formatDateTime(m.createdAt)}</td>
                  <td>{m.itemName}{m.reason && <div className="muted small">{m.reason}</div>}</td>
                  <td>{MOVEMENT[m.type]}</td>
                  <td className="num"><strong className={Number(m.quantity) < 0 ? 'amount-neg' : ''}>{Number(m.quantity) > 0 ? '+' : ''}{qty(m.quantity)}</strong> {m.unit}</td>
                  <td className="muted">{m.createdByName}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}

/** Retseptda ombor dorisi bor qabullar: bir bosishda berish. */
function PendingTab({ data, onDone }) {
  const [busyId, setBusyId] = useState(null)
  const [error, setError] = useState(null)
  const give = async (p) => {
    setBusyId(p.appointmentId)
    setError(null)
    try {
      const left = await stockApi.dispenseAppointment(p.appointmentId)
      onDone(left ? `${p.patientName}: ba'zi dorilar yetmadi, navbatda qoldi` : `${p.patientName}: dorilar berildi`)
    } catch (err) {
      setError(err.message)
    } finally {
      setBusyId(null)
    }
  }
  if (data.loading && !data.data) return <Loading />
  if (!data.data?.length) {
    return <EmptyState title="Berilishi kerak bo'lgan dori yo'q">Shifokor retseptga ombordagi dorini qo'shsa, u avtomatik beriladi. Yetmaganlari shu yerda ko'rinadi.</EmptyState>
  }
  return (
    <div className="stack">
      <Alert>{error}</Alert>
      <ul className="pending-list">
        {data.data.map((p) => {
          const canAny = p.lines.some((l) => l.enough)
          return (
            <li key={p.appointmentId} className="pending-card">
              <div className="pending-head">
                <div>
                  <strong>{p.patientName}</strong>
                  <div className="muted small">{p.doctorName}, {formatDateTime(p.visitAt)}</div>
                </div>
                <button type="button" className="btn btn-primary btn-sm" disabled={busyId === p.appointmentId || !canAny} onClick={() => give(p)}>
                  {busyId === p.appointmentId ? 'Berilmoqda' : 'Hammasini berish'}
                </button>
              </div>
              <ul className="pending-lines">
                {p.lines.map((l) => (
                  <li key={l.itemId}>
                    <span>{l.name}: <strong>{qty(l.remaining)} {l.unit}</strong>{Number(l.dispensed) > 0 && <span className="muted small"> (berilgan {qty(l.dispensed)})</span>}</span>
                    {l.enough ? <span className="badge badge-confirmed">Bor</span> : <span className="badge badge-danger">Yetmaydi (mavjud {qty(l.available)})</span>}
                  </li>
                ))}
              </ul>
            </li>
          )
        })}
      </ul>
    </div>
  )
}

/** Zaxirasi kam mahsulotlar va buyurtma tavsiyasi. Nusxalash — yetkazib beruvchiga yuborish uchun. */
function ReorderTab({ data, items, onReceive }) {
  const [copied, setCopied] = useState(false)
  if (data.loading && !data.data) return <Loading />
  if (!data.data?.length) return <EmptyState title="Buyurtma kerak emas">Zaxirasi kam qolgan mahsulot yo'q.</EmptyState>
  const text = data.data.map((r) => `${r.name} — ${qty(r.suggested)} ${r.unit}`).join('\n')
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(text)
      setCopied(true)
      setTimeout(() => setCopied(false), 2000)
    } catch { /* clipboard bloklangan */ }
  }
  return (
    <div className="stack">
      <p className="muted small">Tavsiya: minimal qoldiqning ikki barobari yoki oxirgi 30 kunlik sarfdan qaysi biri ko'p bo'lsa, shuncha zaxira.</p>
      <div className="table-wrap">
        <table className="table">
          <thead><tr><th>Mahsulot</th><th className="num">Mavjud</th><th className="num">30 kunda sarf</th><th className="num">Buyurtma</th><th /></tr></thead>
          <tbody>
            {data.data.map((r) => (
              <tr key={r.itemId}>
                <td>{r.name}</td>
                <td className="num">{qty(r.available)} {r.unit}</td>
                <td className="num">{qty(r.consumed30)} {r.unit}</td>
                <td className="num"><strong>{qty(r.suggested)} {r.unit}</strong></td>
                <td><button type="button" className="btn btn-ghost btn-sm" onClick={() => onReceive(items.find((i) => i.id === r.itemId) ?? { id: r.itemId, name: r.name, unit: r.unit }, r.suggested)}>Kirim</button></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <div><button type="button" className="btn btn-ghost" onClick={copy}>{copied ? 'Nusxalandi' : "Ro'yxatni nusxalash"}</button></div>
    </div>
  )
}
