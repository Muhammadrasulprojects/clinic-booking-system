import { useMemo, useState } from 'react'
import { doctorPanelApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import StatusBadge from '../../components/StatusBadge.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import { useQueueStream } from '../../hooks/useQueueStream.js'
import RecordDialog from './RecordDialog.jsx'
import PatientHistoryDialog from './PatientHistoryDialog.jsx'
import OrdersDialog from './OrdersDialog.jsx'
import ChatDialog from '../../components/ChatDialog.jsx'
import { addDays, formatLongDate, formatTime, isActiveStatus, parseLocal, startOfWeek, toISODate } from '../../utils/format.js'

const RANGES = [
  { key: 'today', label: 'Bugun' },
  { key: 'tomorrow', label: 'Ertaga' },
  { key: 'week', label: 'Shu hafta' },
]

function rangeFor(key) {
  const today = new Date()
  if (key === 'tomorrow') {
    const t = toISODate(addDays(today, 1))
    return { from: t, to: t }
  }
  if (key === 'week') {
    const monday = startOfWeek(today)
    return { from: toISODate(monday), to: toISODate(addDays(monday, 6)) }
  }
  const t = toISODate(today)
  return { from: t, to: t }
}

export default function DoctorAppointmentsPage() {
  const [range, setRange] = useState('today')
  const [showCancelled, setShowCancelled] = useState(false)
  const [actionError, setActionError] = useState(null)
  const [busyId, setBusyId] = useState(null)
  const [recordFor, setRecordFor] = useState(null)
  const [historyFor, setHistoryFor] = useState(null)
  const [ordersFor, setOrdersFor] = useState(null)
  const [chatFor, setChatFor] = useState(null)
  const { from, to } = rangeFor(range)
  const { data, error, loading, reload } = useLoad(() => doctorPanelApi.appointments(from, to), [from, to])

  const { data: unreadList, reload: reloadUnread } = useLoad(() => doctorPanelApi.chatUnread(), [])
  const unread = Object.fromEntries((unreadList ?? []).map((u) => [u.appointmentId, u.count]))

  // Registrator bemorni "keldi" deb belgilasa, ro'yxat o'zi yangilanadi
  useQueueStream((_, { initial }) => !initial && reload())

  const visible = (data ?? []).filter((a) => showCancelled || a.status !== 'CANCELLED')
  const active = (data ?? []).filter((a) => isActiveStatus(a.status)).length

  // Sana bo'yicha guruhlash (haftalik ko'rinish uchun)
  const groups = useMemo(() => {
    const map = new Map()
    visible.forEach((a) => {
      const day = a.startAt.split('T')[0]
      if (!map.has(day)) map.set(day, [])
      map.get(day).push(a)
    })
    return [...map.entries()]
  }, [visible])

  const act = async (fn, id) => {
    setBusyId(id)
    setActionError(null)
    try {
      await fn(id)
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
        <h1>Qabullar</h1>
        {data && <p className="muted">{active} ta faol qabul</p>}
      </div>

      <div className="toolbar">
        <div className="tabs" role="tablist">
          {RANGES.map((r) => (
            <button
              key={r.key}
              type="button"
              role="tab"
              aria-selected={range === r.key}
              className={`tab${range === r.key ? ' is-active' : ''}`}
              onClick={() => setRange(r.key)}
            >
              {r.label}
            </button>
          ))}
        </div>
        <label className="checkbox">
          <input type="checkbox" checked={showCancelled} onChange={(e) => setShowCancelled(e.target.checked)} />
          Bekor qilinganlarni ko'rsatish
        </label>
      </div>

      <Alert onClose={() => setActionError(null)}>{actionError}</Alert>
      <Alert>{error?.message}</Alert>

      {loading && !data ? (
        <Loading />
      ) : groups.length === 0 ? (
        <EmptyState title="Bu davrda qabullar yo'q">
          Ish vaqtingiz to'g'ri belgilanganini "Ish jadvali" bo'limida tekshiring.
        </EmptyState>
      ) : (
        groups.map(([day, list]) => (
          <section key={day} className="day-group">
            {range === 'week' && <h2 className="h3">{formatLongDate(day)}</h2>}
            <ul className={`appt-list${loading ? ' is-refreshing' : ''}`}>
              {list.map((a) => {
                const started = parseLocal(a.startAt) <= new Date()
                const arrived = !!a.checkedInAt // registrator "keldi" deb belgilagan
                const busy = busyId === a.id
                return (
                  <li key={a.id} className={`appt${a.status === 'CANCELLED' ? ' is-cancelled' : ''}`}>
                    <div className="appt-time">
                      <span className="appt-hour">{formatTime(a.startAt)}</span>
                      <span className="appt-date">
                        {formatTime(a.endAt)} gacha{a.serviceName && `, ${a.serviceName}`}
                      </span>
                    </div>
                    <div className="appt-main">
                      <button type="button" className="appt-title link-btn" onClick={() => setHistoryFor(a)}
                        title="Bemorning qabullar tarixi">
                        {a.patientName}
                      </button>
                      {a.accountName && <span className="muted small">Akkaunt egasi: {a.accountName}</span>}
                      {a.patientPhone ? (
                        <a href={`tel:${a.patientPhone.replace(/\s/g, '')}`} className="muted">
                          {a.patientPhone}
                        </a>
                      ) : (
                        <span className="muted">Telefon ko'rsatilmagan</span>
                      )}
                    </div>
                    <span className="appt-badges">
                      {a.queueTicket && isActiveStatus(a.status) && (
                        <span className={`ticket${a.calledAt ? ' is-called' : ''}`}>{a.queueTicket}</span>
                      )}
                      <StatusBadge status={a.status} />
                    </span>
                    <div className="appt-actions">
                      {a.status === 'PENDING' && !started && (
                        <button type="button" className="btn btn-primary btn-sm" disabled={busy}
                          onClick={() => act(doctorPanelApi.confirm, a.id)}>
                          Tasdiqlash
                        </button>
                      )}
                      {isActiveStatus(a.status) && arrived && (
                        <button type="button" className="btn btn-ghost btn-sm" disabled={busy}
                          onClick={() => act(doctorPanelApi.call, a.id)}>
                          {a.calledAt ? 'Qayta chaqirish' : 'Chaqirish'}
                        </button>
                      )}
                      {isActiveStatus(a.status) && (started || arrived) && (
                        <>
                          <button type="button" className="btn btn-primary btn-sm" disabled={busy}
                            onClick={() => act(doctorPanelApi.complete, a.id)}>
                            O'tkazildi
                          </button>
                          <button type="button" className="btn btn-ghost btn-sm" disabled={busy}
                            onClick={() => act(doctorPanelApi.noShow, a.id)}>
                            Kelmadi
                          </button>
                        </>
                      )}
                      {(a.status === 'COMPLETED' || (isActiveStatus(a.status) && (started || arrived))) && (
                        <button type="button" className="btn btn-ghost btn-sm" onClick={() => setRecordFor(a)}>
                          {a.hasRecord ? 'Tibbiy karta' : "Kartani to'ldirish"}
                        </button>
                      )}
                      {(a.status === 'COMPLETED' || (isActiveStatus(a.status) && (started || arrived))) && (
                        <button type="button" className="btn btn-ghost btn-sm" onClick={() => setOrdersFor(a)}>
                          Buyurtma / qayta qabul
                        </button>
                      )}
                      {a.status !== 'CANCELLED' && a.status !== 'NO_SHOW' && (
                        <button type="button" className="btn btn-ghost btn-sm" onClick={() => setChatFor(a)}>
                          Yozishma
                          {unread[a.id] > 0 && <span className="unread-dot" aria-label="yangi xabarlar">{unread[a.id]}</span>}
                        </button>
                      )}
                    </div>
                  </li>
                )
              })}
            </ul>
          </section>
        ))
      )}

      {recordFor && (
        <RecordDialog appointment={recordFor} onClose={() => setRecordFor(null)} onSaved={reload} />
      )}
      {chatFor && (
        <ChatDialog appointment={chatFor} translate={false}
          api={{ chat: doctorPanelApi.chat, sendChat: doctorPanelApi.sendChat }}
          onClose={() => { setChatFor(null); reloadUnread() }} onRead={reloadUnread} />
      )}
      {ordersFor && <OrdersDialog appointment={ordersFor} onClose={() => setOrdersFor(null)} />}
      {historyFor && (
        <PatientHistoryDialog
          appointment={historyFor}
          onClose={() => setHistoryFor(null)}
        />
      )}
    </div>
  )
}
