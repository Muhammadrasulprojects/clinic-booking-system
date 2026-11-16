import { useState } from 'react'
import { Link } from 'react-router-dom'
import { appointmentApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import StatusBadge from '../../components/StatusBadge.jsx'
import Pagination from '../../components/Pagination.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import RescheduleDialog from './RescheduleDialog.jsx'
import ReviewDialog from './ReviewDialog.jsx'
import Stars from '../../components/Stars.jsx'
import {
  formatDateTime, formatLongDate, formatMoney, formatTime, isActiveStatus, parseLocal,
} from '../../utils/format.js'

const CANCEL_MIN_HOURS = 2 // backenddagi app.booking.cancel-min-hours bilan bir xil

const TABS = [
  { key: 'upcoming', label: 'Kelgusi' },
  { key: 'past', label: "O'tgan" },
]

export default function MyAppointmentsPage() {
  const [scope, setScope] = useState('upcoming')
  const [page, setPage] = useState(0)
  const [toCancel, setToCancel] = useState(null)
  const [toMove, setToMove] = useState(null)
  const [toReview, setToReview] = useState(null)
  const [notice, setNotice] = useState(null)
  const { data, error, loading, reload } = useLoad(() => appointmentApi.my(scope, page), [scope, page])

  const switchTab = (key) => {
    setScope(key)
    setPage(0)
    setNotice(null)
  }

  const canCancel = (a) =>
    isActiveStatus(a.status) && parseLocal(a.startAt) - Date.now() >= CANCEL_MIN_HOURS * 3600 * 1000

  return (
    <div className="container page">
      <div className="page-head">
        <h1>Mening qabullarim</h1>
        <Link to="/doctors" className="btn btn-primary">
          Yangi qabulga yozilish
        </Link>
      </div>

      <div className="tabs" role="tablist">
        {TABS.map((t) => (
          <button
            key={t.key}
            type="button"
            role="tab"
            aria-selected={scope === t.key}
            className={`tab${scope === t.key ? ' is-active' : ''}`}
            onClick={() => switchTab(t.key)}
          >
            {t.label}
          </button>
        ))}
      </div>

      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
      <Alert>{error?.message}</Alert>

      {loading && !data ? (
        <Loading />
      ) : data?.content.length === 0 ? (
        <EmptyState title={scope === 'upcoming' ? "Kelgusi qabullar yo'q" : "O'tgan qabullar yo'q"}>
          {scope === 'upcoming' && <Link to="/doctors">Shifokorni tanlab, qabulga yoziling</Link>}
        </EmptyState>
      ) : (
        <ul className={`appt-list${loading ? ' is-refreshing' : ''}`}>
          {data?.content.map((a) => (
            <li key={a.id} className={`appt${a.status === 'CANCELLED' ? ' is-cancelled' : ''}`}>
              <div className="appt-time">
                <span className="appt-hour">{formatTime(a.startAt)}</span>
                <span className="appt-date">{formatLongDate(a.startAt)}</span>
              </div>
              <div className="appt-main">
                <Link to={`/doctors/${a.doctorId}`} className="appt-title">
                  {a.doctorName}
                </Link>
                <span className="muted">
                  {a.serviceName ?? a.specialtyName}
                  {a.price != null && `, ${formatMoney(a.price)}`}
                </span>
              </div>
              <span className="appt-badges">
                {a.queueTicket && isActiveStatus(a.status) && (
                  <span className="ticket" title="Navbat raqamingiz">{a.queueTicket}</span>
                )}
                <StatusBadge status={a.status} />
              </span>
              <div className="appt-actions">
                {canCancel(a) && (
                  <>
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => setToMove(a)}>
                      Ko'chirish
                    </button>
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => setToCancel(a)}>
                      Bekor qilish
                    </button>
                  </>
                )}
                {a.status === 'COMPLETED' && (a.rating ? (
                  <span className="my-rating" title="Sizning bahoyingiz"><Stars value={a.rating} size="sm" /></span>
                ) : (
                  <button type="button" className="btn btn-primary btn-sm" onClick={() => setToReview(a)}>
                    Baho qoldirish
                  </button>
                ))}
              </div>
              {a.doctorNote && (
                <div className="appt-note">
                  <span className="appt-note-label">Shifokor izohi</span>
                  <p>{a.doctorNote}</p>
                </div>
              )}
            </li>
          ))}
        </ul>
      )}

      {data && <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}

      {scope === 'upcoming' && data?.content.length > 0 && (
        <p className="muted small list-note">Qabulni boshlanishidan kamida {CANCEL_MIN_HOURS} soat oldin ko'chirish yoki bekor qilish mumkin.</p>
      )}

      {toReview && (
        <ReviewDialog
          appointment={toReview}
          onClose={() => setToReview(null)}
          onDone={() => {
            setToReview(null)
            setNotice('Rahmat! Bahoingiz qabul qilindi')
            reload()
          }}
        />
      )}

      {toMove && (
        <RescheduleDialog
          appointment={toMove}
          onClose={() => setToMove(null)}
          onDone={(updated) => {
            setToMove(null)
            setNotice(`Qabul ${formatDateTime(updated.startAt)} ga ko'chirildi`)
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
            await appointmentApi.cancel(toCancel.id)
            setNotice(`${formatDateTime(toCancel.startAt)} dagi qabul bekor qilindi`)
            reload()
          }}
        >
          {toCancel.doctorName} bilan {formatDateTime(toCancel.startAt)} dagi qabul bekor qilinadi. Bu vaqtni boshqa bemor
          band qilishi mumkin.
        </ConfirmDialog>
      )}
    </div>
  )
}
