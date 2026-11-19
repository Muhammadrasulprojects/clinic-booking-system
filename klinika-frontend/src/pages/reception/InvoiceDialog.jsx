import { useEffect, useState } from 'react'
import { receptionApi } from '../../api/endpoints.js'
import Modal from '../../components/Modal.jsx'
import Field from '../../components/Field.jsx'
import Alert from '../../components/Alert.jsx'
import Loading from '../../components/Loading.jsx'
import { useLoad } from '../../hooks/useLoad.js'
import { Link } from 'react-router-dom'
import { INVOICE_STATUS, PAYMENT_METHODS, formatDateTime, formatSum } from '../../utils/format.js'

/**
 * Qabul uchun hisob: ochish, to'lov qabul qilish (qisman ham), bekor qilish.
 * invoice: kunlik ro'yxatdan kelgan hisob (yo'q bo'lsa, hali ochilmagan).
 */
export default function InvoiceDialog({ appointment, invoice: initial, onClose, onChanged }) {
  const [invoice, setInvoice] = useState(null)
  const [loading, setLoading] = useState(!!initial)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (!initial) return
    receptionApi.invoice(initial.id)
      .then(setInvoice)
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false))
  }, [initial])

  const run = async (fn) => {
    setBusy(true)
    setError(null)
    try {
      const result = await fn()
      setInvoice(result)
      onChanged()
      return true
    } catch (e) {
      setError(e.message)
      return false
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal title={`Hisob: ${appointment.patientName}`} onClose={onClose}>
      <div className="stack">
        <p className="muted small">
          {appointment.doctorName}
          {appointment.serviceName && `, ${appointment.serviceName}`}, {formatDateTime(appointment.startAt)}
        </p>
        <Alert>{error}</Alert>
        {loading ? (
          <Loading />
        ) : invoice && invoice.status !== 'CANCELLED' ? (
          <InvoiceView invoice={invoice} busy={busy} run={run} />
        ) : (
          <CreateForm appointment={appointment} busy={busy} run={run} />
        )}
      </div>
    </Modal>
  )
}

function CreateForm({ appointment, busy, run }) {
  const hasPrice = appointment.price != null
  const [amount, setAmount] = useState('')
  const [discount, setDiscount] = useState('')

  const submit = (e) => {
    e.preventDefault()
    run(() =>
      receptionApi.createInvoice({
        appointmentId: appointment.id,
        amount: hasPrice ? null : Number(amount),
        discount: discount === '' ? null : Number(discount),
      }),
    )
  }

  return (
    <form className="stack" onSubmit={submit}>
      <p>
        {hasPrice ? (
          <>Xizmat narxi: <strong>{formatSum(appointment.price)}</strong></>
        ) : (
          'Bu qabulda narx belgilanmagan: summani o\'zingiz kiriting.'
        )}
      </p>
      {!hasPrice && (
        <Field label="Hisob summasi (so'm)" name="amount" type="number" min="0" step="1000" value={amount}
          onChange={(e) => setAmount(e.target.value)} required />
      )}
      <Field label="Chegirma (so'm)" name="discount" type="number" min="0" step="1000" value={discount}
        onChange={(e) => setDiscount(e.target.value)} hint="Bo'sh qoldirsangiz, chegirma yo'q" />
      <div>
        <button type="submit" className="btn btn-primary" disabled={busy || (!hasPrice && !amount)}>
          {busy ? 'Saqlanmoqda' : 'Hisob ochish'}
        </button>
      </div>
    </form>
  )
}

function InvoiceView({ invoice, busy, run }) {
  const [amount, setAmount] = useState(String(Math.round(Number(invoice.debt))))
  const [method, setMethod] = useState('CASH')
  const { data: shift, loading: shiftLoading } = useLoad(() => receptionApi.currentShift(), [invoice.paid])
  const [refunding, setRefunding] = useState(false)
  const [receiptError, setReceiptError] = useState(null)
  const noShift = !shiftLoading && !shift
  const status = INVOICE_STATUS[invoice.status]
  const owed = Number(invoice.debt)

  // To'lovdan keyin qoldiq o'zgaradi: maydonni yangilaymiz
  useEffect(() => setAmount(String(Math.round(Number(invoice.debt)))), [invoice.debt])

  const pay = (e) => {
    e.preventDefault()
    run(() => receptionApi.pay(invoice.id, { amount: Number(amount), method }))
  }

  return (
    <>
      <dl className="invoice-sums">
        <div><dt>Xizmat</dt><dd>{invoice.description}</dd></div>
        <div><dt>Summa</dt><dd>{formatSum(invoice.amount)}</dd></div>
        {Number(invoice.discount) > 0 && <div><dt>Chegirma</dt><dd>−{formatSum(invoice.discount)}</dd></div>}
        <div><dt>To'lanishi kerak</dt><dd><strong>{formatSum(invoice.payable)}</strong></dd></div>
        <div><dt>To'langan</dt><dd>{formatSum(invoice.paid)}</dd></div>
        <div><dt>Qoldiq</dt><dd><strong>{formatSum(invoice.debt)}</strong></dd></div>
        <div><dt>Holat</dt><dd><span className={`badge badge-${status.tone}`}>{status.label}</span></dd></div>
      </dl>

      {invoice.payments?.length > 0 && (
        <div>
          <h3 className="h4">To'lovlar</h3>
          <ul className="payment-list">
            {invoice.payments.map((p) => (
              <li key={p.id}>
                <span>{formatDateTime(p.paidAt)}</span>
                <span>{PAYMENT_METHODS[p.method]}{Number(p.amount) < 0 && ' (qaytarish)'}</span>
                <strong className={Number(p.amount) < 0 ? 'amount-neg' : ''}>{formatSum(p.amount)}</strong>
                <span className="muted small">{p.receivedByName}{p.note && ` · ${p.note}`}</span>
              </li>
            ))}
          </ul>
        </div>
      )}

      {noShift && (Number(invoice.debt) > 0 || Number(invoice.paid) > 0) && (
        <Alert tone="info">To'lov qabul qilish yoki qaytarish uchun smena ochiq bo'lishi kerak. <Link to="/reception/cash">Kassa sahifasida</Link> smenani oching.</Alert>
      )}
      {owed > 0 && !noShift && (
        <form className="pay-form" onSubmit={pay}>
          <Field label="To'lov summasi (so'm)" name="amount" type="number" min="1" max={owed} step="1" value={amount}
            onChange={(e) => setAmount(e.target.value)} />
          <Field label="Turi" name="method" as="select" value={method} onChange={(e) => setMethod(e.target.value)}>
            {Object.entries(PAYMENT_METHODS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </Field>
          <button type="submit" className="btn btn-primary" disabled={busy || !(Number(amount) > 0)}>
            {busy ? 'Saqlanmoqda' : "To'lovni qabul qilish"}
          </button>
        </form>
      )}

      <Alert>{receiptError}</Alert>
      <div className="invoice-actions">
        <button type="button" className="btn btn-ghost btn-sm"
          onClick={() => receptionApi.receipt(invoice.id).catch((e) => setReceiptError(e.message))}>
          Chek / hisob-faktura (PDF)
        </button>
        {Number(invoice.paid) > 0 && !noShift && (
          <button type="button" className="btn btn-ghost btn-sm" onClick={() => setRefunding((r) => !r)}>
            {refunding ? 'Qaytarishni yopish' : 'Pulni qaytarish'}
          </button>
        )}
      </div>
      {refunding && <RefundForm invoice={invoice} busy={busy} run={run} onDone={() => setRefunding(false)} />}

      {Number(invoice.paid) === 0 && (
        <div>
          <button type="button" className="btn btn-ghost btn-sm" disabled={busy}
            onClick={() => run(() => receptionApi.cancelInvoice(invoice.id))}>
            Hisobni bekor qilish
          </button>
        </div>
      )}
    </>
  )
}

function RefundForm({ invoice, busy, run, onDone }) {
  const [amount, setAmount] = useState('')
  const [method, setMethod] = useState('CASH')
  const [reason, setReason] = useState('')

  const submit = async (e) => {
    e.preventDefault()
    const ok = await run(() => receptionApi.refund(invoice.id, { amount: Number(amount), method, reason: reason.trim() }))
    if (ok) onDone()
  }

  return (
    <form className="pay-form" onSubmit={submit}>
      <Field label="Qaytariladigan summa (so'm)" name="refund" type="number" min="1" max={Number(invoice.paid)} step="1"
        value={amount} onChange={(e) => setAmount(e.target.value)} hint={`Ko'pi bilan ${formatSum(invoice.paid)}`} required />
      <Field label="Qaysi usulda qaytarildi" name="refundMethod" as="select" value={method} onChange={(e) => setMethod(e.target.value)}>
        {Object.entries(PAYMENT_METHODS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
      </Field>
      <Field label="Sabab" name="reason" as="textarea" rows={2} value={reason} maxLength={300}
        onChange={(e) => setReason(e.target.value)} required />
      <button type="submit" className="btn btn-primary" disabled={busy || !(Number(amount) > 0) || !reason.trim()}>
        {busy ? 'Saqlanmoqda' : 'Qaytarishni rasmiylashtirish'}
      </button>
    </form>
  )
}
