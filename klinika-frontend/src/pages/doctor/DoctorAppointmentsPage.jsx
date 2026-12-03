import { useMemo, useState } from 'react'
import { doctorPanelApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import StatusBadge from '../../components/StatusBadge.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import { useLive } from '../../hooks/useLive.js'
import RecordDialog from './RecordDialog.jsx'
import PatientHistoryDialog from './PatientHistoryDialog.jsx'
import OrdersDialog from './OrdersDialog.jsx'
import DocumentsDialog from './DocumentsDialog.jsx'
import ChatDialog from '../../components/ChatDialog.jsx'
import DoctorHistory from './DoctorHistory.jsx'
import { addDays, formatLongDate, formatTime, isActiveStatus, parseLocal, startOfWeek, toISODate } from '../../utils/format.js'
import { t, td } from '../../i18n/index.js'

const RANGES = [
  { key: 'today', label: t("Bugun") },
  { key: 'tomorrow', label: t("Ertaga") },
  { key: 'week', label: t("Shu hafta") },
  { key: 'all', label: t("Barcha qabullar") },
]

function rangeFor(key) {
  const today = new Date()
  if (key === 'tomorrow') {
    const day = toISODate(addDays(today, 1))
    return { from: day, to: day }
  }
  if (key === 'week') {
    const monday = startOfWeek(today)
    return { from: toISODate(monday), to: toISODate(addDays(monday, 6)) }
  }
  const day = toISODate(today)
  return { from: day, to: day }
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
  const [docsFor, setDocsFor] = useState(null)
  const { from, to } = rangeFor(range)
  const { data, error, loading, reload } = useLoad(() => doctorPanelApi.appointments(from, to), [from, to], 'doc:appointments')

  const { data: unreadList, reload: reloadUnread } = useLoad(() => doctorPanelApi.chatUnread(), [])
  const unread = Object.fromEntries((unreadList ?? []).map((u) => [u.appointmentId, u.count]))

  // Registrator bemorni "keldi" deb belgilasa, ro'yxat o'zi yangilanadi
  // Yangi yozilish, bekor qilish, bemor kelgani, tahlil tayyor bo'lgani: ro'yxat o'zi yangilanadi
  useLive(['appointments', 'lab'], reload)
  useLive('chat', reloadUnread)

  const visible = (data ?? []).filter((a) => showCancelled || a.status !== 'CANCELLED')
  // Keyingi bemor: chaqirilgan yoki kelgan, bo'lmasa vaqti eng yaqin faol qabul
  const queue = (data ?? []).filter((a) => isActiveStatus(a.status))
  const next = queue.find((a) => a.calledAt) ?? queue.find((a) => a.checkedInAt) ?? queue[0]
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
        <h1>{t("Qabullar")}</h1>
        {data && <p className="muted">{t("{0} ta faol qabul", { 0: active })}</p>}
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
        {range !== 'all' && (
          <label className="checkbox">
            <input type="checkbox" checked={showCancelled} onChange={(e) => setShowCancelled(e.target.checked)} />
            {t("Bekor qilinganlarni ko'rsatish")}
          </label>
        )}
      </div>

      <Alert onClose={() => setActionError(null)}>{actionError}</Alert>
      <Alert>{error?.message}</Alert>

      {range === 'today' && next && (
        <section className="panel next-card" aria-label={t("Keyingi bemor")}>
          <div>
            <span className="muted small">{next.calledAt ? t("Hozir qabulda") : next.checkedInAt ? t("Kutmoqda") : t("Keyingi bemor")}</span>
            <h2 className="h3">{next.patientName}</h2>
            <p className="muted">
              {formatTime(next.startAt)}{next.serviceName && `, ${td(next.serviceName)}`}
              {next.checkedInAt && t(" · registraturaga keldi")}
            </p>
          </div>
          <div className="actions" style={{ marginTop: 0 }}>
            {next.checkedInAt && !next.calledAt && (
              <button type="button" className="btn btn-primary" onClick={() => act(doctorPanelApi.call, next.id)}>{t("Chaqirish")}</button>
            )}
            {(next.checkedInAt || parseLocal(next.startAt) <= new Date()) && (
              <button type="button" className={`btn ${next.checkedInAt && !next.calledAt ? 'btn-ghost' : 'btn-primary'}`} onClick={() => setRecordFor(next)}>
                {next.hasRecord ? t("Tibbiy karta") : t("Qabulni boshlash")}
              </button>
            )}
            <button type="button" className="btn btn-ghost" onClick={() => setHistoryFor(next)}>{t("Bemor tarixi")}</button>
          </div>
        </section>
      )}

      {range === 'all' ? (
        <DoctorHistory onRecord={setRecordFor} onPatient={setHistoryFor}
          onDocs={(a) => setDocsFor({ appointment: a, tab: 'certs' })} />
      ) : loading && !data ? (
        <Loading />
      ) : groups.length === 0 ? (
        <EmptyState title={t("Bu davrda qabullar yo'q")}>
          {t("Ish vaqtingiz to'g'ri belgilanganini \"Ish jadvali\" bo'limida tekshiring.")}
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
                const canWork = a.status === 'COMPLETED' || (isActiveStatus(a.status) && (started || arrived))
                return (
                  <li key={a.id} className={`appt${a.status === 'CANCELLED' ? ' is-cancelled' : ''}`}>
                    <div className="appt-time">
                      <span className="appt-hour">{formatTime(a.startAt)}</span>
                      <span className="appt-date">
                        {t("{0} gacha", { 0: formatTime(a.endAt) })}{a.serviceName && `, ${a.serviceName}`}
                      </span>
                    </div>
                    <div className="appt-main">
                      <button type="button" className="appt-title link-btn" onClick={() => setHistoryFor(a)}
                        title={t("Bemorning qabullar tarixi")}>
                        {a.patientName}
                      </button>
                      {a.accountName && <span className="muted small">{t("Akkaunt egasi: {0}", { 0: a.accountName })}</span>}
                      {a.patientPhone ? (
                        <a href={`tel:${a.patientPhone.replace(/\s/g, '')}`} className="muted">
                          {a.patientPhone}
                        </a>
                      ) : (
                        <span className="muted">{t("Telefon ko'rsatilmagan")}</span>
                      )}
                    </div>
                    <span className="appt-badges">
                      {a.queueTicket && isActiveStatus(a.status) && (
                        <span className={`ticket${a.calledAt ? ' is-called' : ''}`}>{a.queueTicket}</span>
                      )}
                      <StatusBadge status={a.status} />
                    </span>
                    <div className="appt-actions">
                      {a.status === 'PENDING' && !started && !arrived && (
                        <button type="button" className="btn btn-primary btn-sm" disabled={busy}
                          onClick={() => act(doctorPanelApi.confirm, a.id)}>
                          {t("Tasdiqlash")}
                        </button>
                      )}
                      {isActiveStatus(a.status) && arrived && !a.calledAt && (
                        <button type="button" className="btn btn-primary btn-sm" disabled={busy}
                          onClick={() => act(doctorPanelApi.call, a.id)}>
                          {t("Chaqirish")}
                        </button>
                      )}
                      {canWork && (
                        <button type="button"
                          className={`btn btn-sm ${a.hasRecord || (arrived && !a.calledAt) ? 'btn-ghost' : 'btn-primary'}`}
                          onClick={() => setRecordFor(a)}>
                          {a.hasRecord ? t("Tibbiy karta") : a.status === 'COMPLETED' ? t("Kartani to'ldirish") : t("Qabulni boshlash")}
                        </button>
                      )}
                      <details className="more-menu">
                        <summary className="btn btn-ghost btn-sm">{t("Yana")}</summary>
                        <div className="more-menu-list">
                          <button type="button" onClick={() => setHistoryFor(a)}>{t("Bemor tarixi va sog'lig'i")}</button>
                          {canWork && <button type="button" onClick={() => setDocsFor({ appointment: a, tab: 'certs' })}>{t("Ma'lumotnoma berish")}</button>}
                          {canWork && <button type="button" onClick={() => setDocsFor({ appointment: a, tab: 'refs' })}>{t("Boshqa shifokorga yo'llanma")}</button>}
                          {canWork && <button type="button" onClick={() => setOrdersFor(a)}>{t("Tahlil buyurtma / qayta qabul")}</button>}
                          {a.status !== 'CANCELLED' && a.status !== 'NO_SHOW' && (
                            <button type="button" onClick={() => setChatFor(a)}>
                              {t("Bemor bilan yozishma")}
                            </button>
                          )}
                          {isActiveStatus(a.status) && (started || arrived) && (
                            <button type="button" onClick={() => act(doctorPanelApi.complete, a.id)}>{a.hasRecord ? t("Qabulni tugatish") : t("Kartasiz tugatish")}</button>
                          )}
                          {isActiveStatus(a.status) && (started || arrived) && (
                            <button type="button" onClick={() => act(doctorPanelApi.noShow, a.id)}>{t("Bemor kelmadi")}</button>
                          )}
                        </div>
                      </details>
                      {unread[a.id] > 0 && (
                        <button type="button" className="btn btn-ghost btn-sm unread-btn" onClick={() => setChatFor(a)}>
                          {t("{0} ta yangi xabar", { 0: unread[a.id] })}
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
      {docsFor && <DocumentsDialog appointment={docsFor.appointment} initialTab={docsFor.tab} onClose={() => setDocsFor(null)} />}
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
