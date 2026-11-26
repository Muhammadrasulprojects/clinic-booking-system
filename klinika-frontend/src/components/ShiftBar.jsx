import { useState } from 'react'
import { receptionApi } from '../api/endpoints.js'
import { useLoad } from '../hooks/useLoad.js'
import Modal from './Modal.jsx'
import Field from './Field.jsx'
import Alert from './Alert.jsx'
import { PAYMENT_METHODS, formatDateTime, formatSum } from '../utils/format.js'
import { t } from '../i18n/index.js'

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
          {t("Smena yopildi. Kutilgan naqd: {0}, sanalgan: {1}", { 0: formatSum(result.expectedCash), 1: formatSum(result.countedCash) })}
          {Number(result.difference) !== 0 && <>{' '}{t("— farq:")}{' '}<strong>{formatSum(result.difference)}</strong></>}
        </Alert>
      )}
      {shift ? (
        <div className="shift-bar shift-open">
          <div>
            <strong>{t("Smena ochiq")}</strong>
            <span className="muted small"> · {shift.cashierName}, {formatDateTime(shift.openedAt)}</span>
            <div className="muted small">
              {t("Kassada kutilayotgan naqd:")}{' '}<strong>{formatSum(shift.expectedCash)}</strong>
              {' '}{t("(boshlang'ich {0} + naqd tushum {1})", { 0: formatSum(shift.openingCash), 1: formatSum(shift.byMethod.CASH) })}
            </div>
          </div>
          <button type="button" className="btn btn-ghost btn-sm" onClick={() => setDialog('close')}>{t("Smenani yopish")}</button>
        </div>
      ) : (
        <div className="shift-bar shift-closed">
          <div>
            <strong>{t("Smena yopiq")}</strong>
            <div className="muted small">{t("To'lov qabul qilish uchun avval smenani oching.")}</div>
          </div>
          <button type="button" className="btn btn-primary btn-sm" onClick={() => setDialog('open')}>{t("Smenani ochish")}</button>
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
    <Modal title={t("Smenani ochish")} onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <Alert>{error}</Alert>
        <Field label={t("Kassadagi boshlang'ich naqd (so'm)")} name="cash" type="number" min="0" step="1000" value={cash}
          onChange={(e) => setCash(e.target.value)} hint={t("Smena boshida kassa tortmasidagi naqd pulni sanab kiriting")} required />
        <div><button type="submit" className="btn btn-primary" disabled={busy}>{busy ? t("Ochilmoqda") : t("Smenani ochish")}</button></div>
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
    <Modal title={t("Smenani yopish")} onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <Alert>{error}</Alert>
        <dl className="invoice-sums">
          {Object.entries(shift.byMethod).map(([m, v]) => (
            <div key={m}><dt>{t("{0} (sof)", { 0: PAYMENT_METHODS[m] })}</dt><dd>{formatSum(v)}</dd></div>
          ))}
          {Number(shift.refunds) < 0 && <div><dt>{t("Shundan qaytarilgan")}</dt><dd>{formatSum(shift.refunds)}</dd></div>}
          <div><dt>{t("Kassada bo'lishi kerak naqd")}</dt><dd><strong>{formatSum(shift.expectedCash)}</strong></dd></div>
        </dl>
        <Field label={t("Sanalgan naqd (so'm)")} name="counted" type="number" min="0" step="1" value={counted}
          onChange={(e) => setCounted(e.target.value)} required
          hint={diff === null ? t("Kassadagi pulni sanab kiriting") : diff === 0 ? t("Summa mos keladi") : t("Farq: {0}", { 0: formatSum(diff) })} />
        {diff !== null && diff !== 0 && (
          <Field label={t("Farq sababi")} name="note" as="textarea" rows={2} value={note} maxLength={300}
            onChange={(e) => setNote(e.target.value)} />
        )}
        <div><button type="submit" className="btn btn-primary" disabled={busy || counted === ''}>{busy ? t("Yopilmoqda") : t("Smenani yopish")}</button></div>
      </form>
    </Modal>
  )
}
