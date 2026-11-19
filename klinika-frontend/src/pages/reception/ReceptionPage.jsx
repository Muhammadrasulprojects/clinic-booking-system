import { useState } from 'react'
import { doctorApi, queueApi, receptionApi } from '../../api/endpoints.js'
import Modal from '../../components/Modal.jsx'
import LabUploadForm from '../../components/LabUploadForm.jsx'
import { useLoad } from '../../hooks/useLoad.js'
import { useQueueStream } from '../../hooks/useQueueStream.js'
import StatusBadge from '../../components/StatusBadge.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Field from '../../components/Field.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import NewAppointmentDialog from './NewAppointmentDialog.jsx'
import InvoiceDialog from './InvoiceDialog.jsx'
import { INVOICE_STATUS, formatDateTime, formatLongDate, formatMoney, formatTime, isActiveStatus, toISODate } from '../../utils/format.js'

export default function ReceptionPage() {
  const today = toISODate(new Date())
  const [date, setDate] = useState(today)
  const [doctorId, setDoctorId] = useState('')
  const [creating, setCreating] = useState(false)
  const [toCancel, setToCancel] = useState(null)
  const [labFor, setLabFor] = useState(null)
  const [invoiceFor, setInvoiceFor] = useState(null)
  const [notice, setNotice] = useState(null)
  const [actionError, setActionError] = useState(null)
  const [busyId, setBusyId] = useState(null)

  const { data: doctors } = useLoad(() => doctorApi.list({ size: 100 }), [])
  const { data, error, loading, reload } = useLoad(() => receptionApi.appointments(date, doctorId), [date, doctorId])

  const { data: invoices, reload: reloadInvoices } = useLoad(() => receptionApi.invoices(date), [date])
  const invoiceOf = (appointmentId) => (invoices ?? []).find((i) => i.appointmentId === appointmentId && i.status !== 'CANCELLED')

  // Shifokorlar bo'yicha bugungi navbat va taxminiy kutish vaqti
  const { data: waits, reload: reloadWaits } = useLoad(() => queueApi.waits(), [])

  // Shifokor bemorni chaqirsa yoki qabulni yakunlasa, ro'yxat o'zi yangilanadi
  useQueueStream((_, { initial }) => { if (!initial) { reload(); reloadWaits() } })

  const isToday = date === today
  const waiting = (data ?? []).filter((a) => a.checkedInAt && isActiveStatus(a.status)).length

  const checkIn = async (a) => {
    setBusyId(a.id)
    setActionError(null)
    try {
      const updated = await receptionApi.checkIn(a.id)
      setNotice(`${a.patientName}: navbat raqami ${updated.queueTicket}`)
      reload()
    } catch (err) {
      setActionError(err.message)
    } finally {
      setBusyId(null)
    }
  }

  return (
    <div className="container page">
      <div className="page-head">
        <h1>Registratura</h1>
        <div className="head-actions">
          <a href="/queue" target="_blank" rel="noreferrer" className="btn btn-ghost">
            Navbat ekrani
          </a>
          <button type="button" className="btn btn-primary" onClick={() => setCreating(true)}>
            Bemorni yozish
          </button>
        </div>
      </div>

      <div className="filters">
        <Field label="Sana" name="date" type="date" value={date} onChange={(e) => e.target.value && setDate(e.target.value)} />
        <Field label="Shifokor" name="doctorId" as="select" value={doctorId} onChange={(e) => setDoctorId(e.target.value)}>
          <option value="">Barchasi</option>
          {(doctors?.content ?? []).map((d) => (
            <option key={d.id} value={d.id}>
              {d.fullName}
            </option>
          ))}
        </Field>
        {!isToday && (
          <button type="button" className="btn btn-ghost filters-reset" onClick={() => setDate(today)}>
            Bugunga qaytish
          </button>
        )}
      </div>

      <p className="muted">
        {formatLongDate(date)}
        {data && `: ${data.length} ta qabul`}
        {isToday && waiting > 0 && `, ${waiting} kishi navbatda`}
      </p>

      {isToday && waits?.length > 0 && (
        <ul className="wait-strip" aria-label="Shifokorlar navbati">
          {waits.map((w) => (
            <li key={w.doctorId}>
              <strong>{w.doctorName}</strong>
              <span>{w.waiting} kishi kutmoqda{w.inService && ", qabulda"}</span>
              <span className="muted small">yangi kelgan ≈ {w.estimatedMinutes} daqiqa</span>
            </li>
          ))}
        </ul>
      )}

      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
      <Alert onClose={() => setActionError(null)}>{actionError}</Alert>
      <Alert>{error?.message}</Alert>

      {loading && !data ? (
        <Loading />
      ) : data?.length === 0 ? (
        <EmptyState title="Bu kunga qabullar yo'q">Bemor qo'ng'iroq qilsa yoki kelsa, "Bemorni yozish" tugmasini bosing.</EmptyState>
      ) : (
        <ul className={`appt-list${loading ? ' is-refreshing' : ''}`}>
          {data?.map((a) => {
            const active = isActiveStatus(a.status)
            return (
              <li key={a.id} className={`appt${a.status === 'CANCELLED' ? ' is-cancelled' : ''}`}>
                <div className="appt-time">
                  <span className="appt-hour">{formatTime(a.startAt)}</span>
                  <span className="appt-date">{formatTime(a.endAt)} gacha</span>
                </div>
                <div className="appt-main">
                  <span className="appt-title">{a.patientName}</span>
                  {a.accountName && <span className="muted small">Akkaunt egasi: {a.accountName}</span>}
                  <span className="muted">
                    {a.patientPhone ?? "Telefon yo'q"}
                  </span>
                  <span className="muted small">
                    {a.doctorName}
                    {a.serviceName && `, ${a.serviceName}`}
                    {a.price != null && `, ${formatMoney(a.price)}`}
                  </span>
                </div>
                <span className="appt-badges">
                  {a.queueTicket && active && (
                    <span className={`ticket${a.calledAt ? ' is-called' : ''}`}>{a.queueTicket}</span>
                  )}
                  <StatusBadge status={a.status} />
                </span>
                <div className="appt-actions">
                  {active && isToday && !a.checkedInAt && (
                    <button type="button" className="btn btn-primary btn-sm" disabled={busyId === a.id} onClick={() => checkIn(a)}>
                      Keldi
                    </button>
                  )}
                  {a.status !== 'CANCELLED' && a.status !== 'NO_SHOW' && (
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => setInvoiceFor(a)}>
                      {invoiceOf(a.id) ? (
                        <>Hisob <span className={`badge badge-${INVOICE_STATUS[invoiceOf(a.id).status].tone}`}>{INVOICE_STATUS[invoiceOf(a.id).status].label}</span></>
                      ) : 'Hisob ochish'}
                    </button>
                  )}
                  {a.status !== 'CANCELLED' && (
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => setLabFor(a)}>
                      Tahlil yuklash
                    </button>
                  )}
                  {active && (
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => setToCancel(a)}>
                      Bekor qilish
                    </button>
                  )}
                </div>
              </li>
            )
          })}
        </ul>
      )}

      {creating && (
        <NewAppointmentDialog
          doctors={doctors?.content ?? []}
          onClose={() => setCreating(false)}
          onDone={(appointment) => {
            setCreating(false)
            setNotice(`${appointment.patientName} ${formatDateTime(appointment.startAt)} ga yozildi (${appointment.doctorName})`)
            setDate(appointment.startAt.split('T')[0])
            reload()
          }}
        />
      )}

      {toCancel && (
        <ConfirmDialog
          title="Qabulni bekor qilish"
          confirmText="Qabulni bekor qilish"
          danger
          onClose={() => setToCancel(null)}
          onConfirm={async () => {
            await receptionApi.cancel(toCancel.id)
            setNotice(`${toCancel.patientName}ning ${formatTime(toCancel.startAt)} dagi qabuli bekor qilindi`)
            reload()
          }}
        >
          {toCancel.patientName}, {toCancel.doctorName}, {formatDateTime(toCancel.startAt)}. Bemorga bekor qilingani
          haqida xabar yuboriladi (emaili bo'lsa).
        </ConfirmDialog>
      )}
      {invoiceFor && (
        <InvoiceDialog
          appointment={invoiceFor}
          invoice={invoiceOf(invoiceFor.id)}
          onClose={() => setInvoiceFor(null)}
          onChanged={reloadInvoices}
        />
      )}
      {labFor && (
        <Modal title={`Tahlil natijasi: ${labFor.patientName}`} onClose={() => setLabFor(null)}>
          <div className="stack">
            <p className="muted">
              Fayl bemorning tibbiy kartasiga qo'shiladi. Uni bemor va davolovchi shifokorlar ko'radi, registratura
              yuklangan faylni keyin ocha olmaydi.
            </p>
            <LabUploadForm
              upload={(title, file) => receptionApi.uploadLab(labFor.id, title, file)}
              onDone={(result) => {
                setNotice(`${labFor.patientName}: "${result.title}" yuklandi`)
                setLabFor(null)
              }}
            />
          </div>
        </Modal>
      )}
    </div>
  )
}
