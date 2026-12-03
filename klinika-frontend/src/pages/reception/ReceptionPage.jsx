import { useState } from 'react'
import { doctorApi, queueApi, receptionApi } from '../../api/endpoints.js'
import Modal from '../../components/Modal.jsx'
import LabUploadForm from '../../components/LabUploadForm.jsx'
import { useLoad } from '../../hooks/useLoad.js'
import { useLive } from '../../hooks/useLive.js'
import { can, useAuth } from '../../auth/AuthContext.jsx'
import StatusBadge from '../../components/StatusBadge.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Field from '../../components/Field.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import NewAppointmentDialog from './NewAppointmentDialog.jsx'
import PatientPasswordDialog from './PatientPasswordDialog.jsx'
import InvoiceDialog from './InvoiceDialog.jsx'
import { INVOICE_STATUS, formatDateTime, formatLongDate, formatMoney, formatTime, isActiveStatus, toISODate } from '../../utils/format.js'
import { t, td } from '../../i18n/index.js'

export default function ReceptionPage() {
  const { user } = useAuth()
  const canBook = can(user, 'APPOINTMENTS')
  const canCash = can(user, 'CASH')
  const today = toISODate(new Date())
  const [date, setDate] = useState(today)
  const [doctorId, setDoctorId] = useState('')
  const [creating, setCreating] = useState(false)
  const [passwordFor, setPasswordFor] = useState(false)
  const [toCancel, setToCancel] = useState(null)
  const [labFor, setLabFor] = useState(null)
  const [invoiceFor, setInvoiceFor] = useState(null)
  const [notice, setNotice] = useState(null)
  const [actionError, setActionError] = useState(null)
  const [busyId, setBusyId] = useState(null)

  const { data: doctors } = useLoad(() => doctorApi.list({ size: 100 }), [], 'rec:doctors')
  const { data, error, loading, reload } = useLoad(() => receptionApi.appointments(date, doctorId), [date, doctorId], 'rec:appointments')

  const { data: invoices, reload: reloadInvoices } = useLoad(() => receptionApi.invoices(date), [date], 'rec:invoices')
  const invoiceOf = (appointmentId) => (invoices ?? []).find((i) => i.appointmentId === appointmentId && i.status !== 'CANCELLED')

  // Shifokorlar bo'yicha bugungi navbat va taxminiy kutish vaqti
  const { data: waits, reload: reloadWaits } = useLoad(() => queueApi.waits(), [])

  // Boshqa registrator yozsa, shifokor bemorni chaqirsa yoki to'lov qabul qilinsa, ro'yxat o'zi yangilanadi
  useLive(['appointments', 'billing'], () => {
    reload()
    reloadWaits()
    reloadInvoices()
  })

  const isToday = date === today
  const waiting = (data ?? []).filter((a) => a.checkedInAt && isActiveStatus(a.status)).length

  const checkIn = async (a) => {
    setBusyId(a.id)
    setActionError(null)
    try {
      const updated = await receptionApi.checkIn(a.id)
      setNotice(t("{0}: navbat raqami {1}", { 0: a.patientName, 1: updated.queueTicket }))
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
        <h1>{t("Registratura")}</h1>
        <div className="head-actions">
          <a href="/queue" target="_blank" rel="noreferrer" className="btn btn-ghost">
            {t("Navbat ekrani")}
          </a>
          <button type="button" className="btn btn-ghost" onClick={() => setPasswordFor(true)}>
            {t("Bemor paroli")}
          </button>
          {canBook && (
            <button type="button" className="btn btn-primary" onClick={() => setCreating(true)}>
              {t("Bemorni yozish")}
            </button>
          )}
        </div>
      </div>

      <div className="filters">
        <Field label={t("Sana")} name="date" type="date" value={date} onChange={(e) => e.target.value && setDate(e.target.value)} />
        <Field label={t("Shifokor")} name="doctorId" as="select" value={doctorId} onChange={(e) => setDoctorId(e.target.value)}>
          <option value="">{t("Barchasi")}</option>
          {(doctors?.content ?? []).map((d) => (
            <option key={d.id} value={d.id}>
              {d.fullName}
            </option>
          ))}
        </Field>
        {!isToday && (
          <button type="button" className="btn btn-ghost filters-reset" onClick={() => setDate(today)}>
            {t("Bugunga qaytish")}
          </button>
        )}
      </div>

      <p className="muted">
        {formatLongDate(date)}
        {data && t(": {0} ta qabul", { 0: data.length })}
        {isToday && waiting > 0 && t(", {0} kishi navbatda", { 0: waiting })}
      </p>

      {isToday && waits?.length > 0 && (
        <ul className="wait-strip" aria-label={t("Shifokorlar navbati")}>
          {waits.map((w) => (
            <li key={w.doctorId}>
              <strong>{w.doctorName}</strong>
              <span>{w.inService ? t("{0} kishi kutmoqda, bittasi qabulda", { 0: w.waiting }) : t("{0} kishi kutmoqda", { 0: w.waiting })}</span>
              <span className="muted small">{t("yangi kelgan ≈ {0} daqiqa", { 0: w.estimatedMinutes })}</span>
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
        <EmptyState title={t("Bu kunga qabullar yo'q")}>{t("Bemor qo'ng'iroq qilsa yoki kelsa, \"Bemorni yozish\" tugmasini bosing.")}</EmptyState>
      ) : (
        <ul className={`appt-list${loading ? ' is-refreshing' : ''}`}>
          {data?.map((a) => {
            const active = isActiveStatus(a.status)
            return (
              <li key={a.id} className={`appt${a.status === 'CANCELLED' ? ' is-cancelled' : ''}`}>
                <div className="appt-time">
                  <span className="appt-hour">{formatTime(a.startAt)}</span>
                  <span className="appt-date">{t("{0} gacha", { 0: formatTime(a.endAt) })}</span>
                </div>
                <div className="appt-main">
                  <span className="appt-title">{a.patientName}</span>
                  {a.accountName && <span className="muted small">{t("Akkaunt egasi: {0}", { 0: a.accountName })}</span>}
                  <span className="muted">
                    {a.patientPhone ?? t("Telefon yo'q")}
                  </span>
                  <span className="muted small">
                    {a.doctorName}
                    {a.serviceName && `, ${td(a.serviceName)}`}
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
                  {canBook && active && isToday && !a.checkedInAt && (
                    <button type="button" className="btn btn-primary btn-sm" disabled={busyId === a.id} onClick={() => checkIn(a)}>
                      {t("Keldi")}
                    </button>
                  )}
                  {canCash && a.status !== 'CANCELLED' && a.status !== 'NO_SHOW' && (
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => setInvoiceFor(a)}>
                      {invoiceOf(a.id) ? (
                        <>{t("Hisob")}{' '}<span className={`badge badge-${INVOICE_STATUS[invoiceOf(a.id).status].tone}`}>{INVOICE_STATUS[invoiceOf(a.id).status].label}</span></>
                      ) : t("Hisob ochish")}
                    </button>
                  )}
                  {canBook && a.status !== 'CANCELLED' && (
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => setLabFor(a)}>
                      {t("Tahlil yuklash")}
                    </button>
                  )}
                  {canBook && active && (
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => setToCancel(a)}>
                      {t("Bekor qilish")}
                    </button>
                  )}
                </div>
              </li>
            )
          })}
        </ul>
      )}

      {passwordFor && <PatientPasswordDialog onClose={() => setPasswordFor(false)} />}

      {creating && (
        <NewAppointmentDialog
          doctors={doctors?.content ?? []}
          onClose={() => setCreating(false)}
          onDone={(appointment) => {
            setCreating(false)
            setNotice(t("{0} {1} ga yozildi ({2})", { 0: appointment.patientName, 1: formatDateTime(appointment.startAt), 2: appointment.doctorName }))
            setDate(appointment.startAt.split('T')[0])
            reload()
          }}
        />
      )}

      {toCancel && (
        <ConfirmDialog
          title={t("Qabulni bekor qilish")}
          confirmText={t("Qabulni bekor qilish")}
          danger
          onClose={() => setToCancel(null)}
          onConfirm={async () => {
            await receptionApi.cancel(toCancel.id)
            setNotice(t("{0}ning {1} dagi qabuli bekor qilindi", { 0: toCancel.patientName, 1: formatTime(toCancel.startAt) }))
            reload()
          }}
        >
          {t("{0}, {1}, {2}. Bemorga bekor qilingani haqida xabar yuboriladi (emaili bo'lsa).", { 0: toCancel.patientName, 1: toCancel.doctorName, 2: formatDateTime(toCancel.startAt) })}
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
        <Modal title={t("Tahlil natijasi: {0}", { 0: labFor.patientName })} onClose={() => setLabFor(null)}>
          <div className="stack">
            <p className="muted">
              {t("Fayl bemorning tibbiy kartasiga qo'shiladi. Uni bemor va davolovchi shifokorlar ko'radi, registratura yuklangan faylni keyin ocha olmaydi.")}
            </p>
            <LabUploadForm
              upload={(title, file) => receptionApi.uploadLab(labFor.id, title, file)}
              onDone={(result) => {
                setNotice(t("{0}: \"{1}\" yuklandi", { 0: labFor.patientName, 1: result.title }))
                setLabFor(null)
              }}
            />
          </div>
        </Modal>
      )}
    </div>
  )
}
