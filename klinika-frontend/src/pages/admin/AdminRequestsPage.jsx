import { useState } from 'react'
import { requestApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useLive } from '../../hooks/useLive.js'
import Alert from '../../components/Alert.jsx'
import Loading from '../../components/Loading.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Modal from '../../components/Modal.jsx'
import Field from '../../components/Field.jsx'
import { DAYS_OF_WEEK, formatDateTime } from '../../utils/format.js'
import { REQUEST_STATUS, requestTitle } from '../doctor/MyRequests.jsx'
import { t } from '../../i18n/index.js'

const FILTERS = [
  { key: 'PENDING', label: t("Kutilayotganlar") },
  { key: 'APPROVED', label: t("Tasdiqlanganlar") },
  { key: 'REJECTED', label: t("Rad etilganlar") },
]

const dayLabel = (key) => DAYS_OF_WEEK.find((d) => d.key === key)?.label ?? key

function Week({ days }) {
  if (!days?.length) return <span className="muted">{t("Hamma kun dam")}</span>
  return (
    <ul className="week-mini">
      {days.map((d) => (
        <li key={d.dayOfWeek}>
          <span>{dayLabel(d.dayOfWeek)}</span> {d.startTime}–{d.endTime}
        </li>
      ))}
    </ul>
  )
}

/** Shifokorlarning jadval va ta'til so'rovlari: administrator tasdiqlaydi yoki rad etadi. */
export default function AdminRequestsPage() {
  const [filter, setFilter] = useState('PENDING')
  const { data, error, loading, reload } = useLoad(() => requestApi.list(filter), [filter], 'admin:requests')
  useLive('requests', reload)
  const [deciding, setDeciding] = useState(null) // { request, mode: 'approve' | 'reject' }
  const [message, setMessage] = useState(null)

  const done = (text) => {
    setDeciding(null)
    setMessage({ tone: 'success', text })
    reload()
  }

  return (
    <div className="container page narrow">
      <h1>{t("Shifokor so'rovlari")}</h1>
      <p className="muted measure">
        {t("Shifokorlar ish jadvali va ta'tilni o'zlari o'zgartira olmaydi: so'rov yuboradi, siz tasdiqlaysiz. Qaror shifokorga xabar sifatida boradi.")}
      </p>
      <div className="tabs" role="tablist">
        {FILTERS.map((f) => (
          <button key={f.key} type="button" role="tab" aria-selected={filter === f.key}
            className={`tab${filter === f.key ? ' is-active' : ''}`} onClick={() => setFilter(f.key)}>
            {f.label}
          </button>
        ))}
      </div>
      {message && <Alert tone={message.tone} onClose={() => setMessage(null)}>{message.text}</Alert>}
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : data?.length === 0 ? (
        <EmptyState title={filter === 'PENDING' ? t("Yangi so'rovlar yo'q") : t("So'rovlar yo'q")} />
      ) : (
        <ul className="request-list">
          {data?.map((r) => {
            const st = REQUEST_STATUS[r.status]
            return (
              <li key={r.id} className="panel request-card">
                <div className="request-head">
                  <div>
                    <strong>{r.doctorName}</strong>
                    <div className="muted small">{formatDateTime(r.createdAt)}</div>
                  </div>
                  <span className={`badge badge-${st.tone}`}>{st.label}</span>
                </div>
                <h3 className="h4">{requestTitle(r)}</h3>
                {r.reason && <p className="muted">{t("Sabab: {0}", { 0: r.reason })}</p>}
                {r.type === 'SCHEDULE' && (
                  <div className="request-compare">
                    <div><h4 className="small muted">{t("Hozirgi jadval")}</h4><Week days={r.currentDays} /></div>
                    <div><h4 className="small muted">{t("So'ralgan jadval")}</h4><Week days={r.days} /></div>
                  </div>
                )}
                {r.type === 'TIME_OFF' && r.status === 'PENDING' && r.affected > 0 && (
                  <Alert tone="info">{t("Shu kunlarga {0} ta faol qabul yozilgan. Tasdiqlashda ularni bekor qilishni tanlaysiz.", { 0: r.affected })}</Alert>
                )}
                {r.status !== 'PENDING' && (
                  <p className="muted small">
                    {r.decidedByName && `${r.decidedByName}, `}{r.decidedAt && formatDateTime(r.decidedAt)}
                    {r.decisionNote && ` · ${r.decisionNote}`}
                  </p>
                )}
                {r.status === 'PENDING' && (
                  <div className="actions request-actions">
                    <button type="button" className="btn btn-primary" onClick={() => setDeciding({ request: r, mode: 'approve' })}>{t("Tasdiqlash")}</button>
                    <button type="button" className="btn btn-ghost" onClick={() => setDeciding({ request: r, mode: 'reject' })}>{t("Rad etish")}</button>
                  </div>
                )}
              </li>
            )
          })}
        </ul>
      )}
      {deciding && <DecisionDialog {...deciding} onClose={() => setDeciding(null)} onDone={done} />}
    </div>
  )
}

function DecisionDialog({ request, mode, onClose, onDone }) {
  const approve = mode === 'approve'
  const [cancelExisting, setCancelExisting] = useState(false)
  const [note, setNote] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const needsChoice = approve && request.type === 'TIME_OFF' && request.affected > 0

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      if (approve) await requestApi.approve(request.id, cancelExisting, note)
      else await requestApi.reject(request.id, note.trim())
      onDone(approve ? t("So'rov tasdiqlandi") : t("So'rov rad etildi"))
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal title={approve ? t("So'rovni tasdiqlash") : t("So'rovni rad etish")} onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <p><strong>{request.doctorName}</strong>: {requestTitle(request)}</p>
        <Alert>{error}</Alert>
        {needsChoice && (
          <label className="checkbox">
            <input type="checkbox" checked={cancelExisting} onChange={(e) => setCancelExisting(e.target.checked)} />
            {t("Shu kunlardagi {0} ta qabulni bekor qilish (bemorlarga xabar boradi)", { 0: request.affected })}
          </label>
        )}
        <Field label={approve ? t("Izoh (ixtiyoriy)") : t("Rad etish sababi")} name="note" as="textarea" rows={3} maxLength={300}
          value={note} onChange={(e) => setNote(e.target.value)} required={!approve} />
        <div>
          <button type="submit" className="btn btn-primary" disabled={busy || (!approve && !note.trim()) || (needsChoice && !cancelExisting)}>
            {approve ? t("Tasdiqlash") : t("Rad etish")}
          </button>
        </div>
        {needsChoice && !cancelExisting && <p className="muted small">{t("Davom etish uchun qabullarni bekor qilishga rozilik bering.")}</p>}
      </form>
    </Modal>
  )
}
