import { useState } from 'react'
import { receptionApi } from '../api/endpoints.js'
import { useLoad } from '../hooks/useLoad.js'
import Modal from './Modal.jsx'
import Field from './Field.jsx'
import Alert from './Alert.jsx'
import { PAYMENT_METHODS, formatDateTime, formatSum } from '../utils/format.js'

/**
 * Kassa smenasi: ochish va yopish. To'lov faqat ochiq smenada qabul qilinadi.
 * Yopishda sanalgan naqd pul kutilgan summa bilan solishtiriladi.
 */
export default function ShiftBar({ onChanged }) {
  const { data: shift, error, loading, reload } = useLoad(() => receptionApi.currentShift(), [])
  const [dialog, setDialog] = useState(null) // 'open' | 'close'
  const [result, setResult] = useState(null) // yopilgan smena hisoboti

  const changed = () => {
    setDialog(null)
    reload()
    onChanged?.()
  }

  if (loading && shift === null && !error) return null

  return (
    <>
      <Alert>{error?.message}</Alert>
      {result && (
        <Alert tone={Number(result.difference) === 0 ? 'success' : 'info'} onClose={() => setResult(null)}>
          Smena yopildi. Kutilgan naqd: {formatSum(result.expectedCash)}, sanalgan: {formatSum(result.countedCash)}
          {Number(result.difference) !== 0 && <> — farq: <strong>{formatSum(result.difference)}</strong></>}
        </Alert>
      )}
      {shift ? (
        <div className="shift-bar shift-open">
          <div>
            <strong>Smena ochiq</strong>
            <span className="muted small"> · {shift.cashierName}, {formatDateTime(shift.openedAt)}</span>
            <div className="muted small">
              Kassada kutilayotgan naqd: <strong>{formatSum(shift.expectedCash)}</strong>
              {' '}(boshlang'ich {formatSum(shift.openingCash)} + naqd tushum {formatSum(shift.byMethod.CASH)})
            </div>
          </div>
          <button type="button" className="btn btn-ghost btn-sm" onClick={() => setDialog('close')}>Smenani yopish</button>
        </div>
      ) : (
        <div className="shift-bar shift-closed">
          <div>
            <strong>Smena yopiq</strong>
            <div className="muted small">To'lov qabul qilish uchun avval smenani oching.</div>
          </div>
          <button type="button" className="btn btn-primary btn-sm" onClick={() => setDialog('open')}>Smenani ochish</button>
        </div>
      )}
      {dialog === 'open' && <OpenDialog onClose={() => setDialog(null)} onDone={changed} />}
      {dialog === 'close' && shift && (
        <CloseDialog shift={shift} onClose={() => setDialog(null)} onDone={(r) => { setResult(r); changed() }} />
      )}
    </>
  )
}

function OpenDialog({ onClose, onDone }) {
  const [cash, setCash] = useState('0')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await receptionApi.openShift(Number(cash || 0))
      onDone()
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal title="Smenani ochish" onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <Alert>{error}</Alert>
        <Field label="Kassadagi boshlang'ich naqd (so'm)" name="cash" type="number" min="0" step="1000" value={cash}
          onChange={(e) => setCash(e.target.value)} hint="Smena boshida kassa tortmasidagi naqd pulni sanab kiriting" required />
        <div><button type="submit" className="btn btn-primary" disabled={busy}>{busy ? 'Ochilmoqda' : 'Smenani ochish'}</button></div>
      </form>
    </Modal>
  )
}

function CloseDialog({ shift, onClose, onDone }) {
  const [counted, setCounted] = useState('')
  const [note, setNote] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const diff = counted === '' ? null : Number(counted) - Number(shift.expectedCash)

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      onDone(await receptionApi.closeShift(shift.id, Number(counted), note.trim() || null))
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal title="Smenani yopish" onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <Alert>{error}</Alert>
        <dl className="invoice-sums">
          {Object.entries(shift.byMethod).map(([m, v]) => (
            <div key={m}><dt>{PAYMENT_METHODS[m]} (sof)</dt><dd>{formatSum(v)}</dd></div>
          ))}
          {Number(shift.refunds) < 0 && <div><dt>Shundan qaytarilgan</dt><dd>{formatSum(shift.refunds)}</dd></div>}
          <div><dt>Kassada bo'lishi kerak naqd</dt><dd><strong>{formatSum(shift.expectedCash)}</strong></dd></div>
        </dl>
        <Field label="Sanalgan naqd (so'm)" name="counted" type="number" min="0" step="1" value={counted}
          onChange={(e) => setCounted(e.target.value)} required
          hint={diff === null ? 'Kassadagi pulni sanab kiriting' : diff === 0 ? 'Summa mos keladi' : `Farq: ${formatSum(diff)}`} />
        {diff !== null && diff !== 0 && (
          <Field label="Farq sababi" name="note" as="textarea" rows={2} value={note} maxLength={300}
            onChange={(e) => setNote(e.target.value)} />
        )}
        <div><button type="submit" className="btn btn-primary" disabled={busy || counted === ''}>{busy ? 'Yopilmoqda' : 'Smenani yopish'}</button></div>
      </form>
    </Modal>
  )
}
