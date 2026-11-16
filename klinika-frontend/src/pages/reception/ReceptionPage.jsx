import { useState } from 'react'
import { doctorApi, receptionApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useQueueStream } from '../../hooks/useQueueStream.js'
import StatusBadge from '../../components/StatusBadge.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Field from '../../components/Field.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import NewAppointmentDialog from './NewAppointmentDialog.jsx'
import { formatDateTime, formatLongDate, formatMoney, formatTime, isActiveStatus, toISODate } from '../../utils/format.js'

export default function ReceptionPage() {
  const today = toISODate(new Date())
  const [date, setDate] = useState(today)
  const [doctorId, setDoctorId] = useState('')
  const [creating, setCreating] = useState(false)
  const [toCancel, setToCancel] = useState(null)
  const [notice, setNotice] = useState(null)
  const [actionError, setActionError] = useState(null)
  const [busyId, setBusyId] = useState(null)

  const { data: doctors } = useLoad(() => doctorApi.list({ size: 100 }), [])
  const { data, error, loading, reload } = useLoad(() => receptionApi.appointments(date, doctorId), [date, doctorId])

  // Shifokor bemorni chaqirsa yoki qabulni yakunlasa, ro'yxat o'zi yangilanadi
  useQueueStream((_, { initial }) => !initial && reload())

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
    </div>
  )
}
