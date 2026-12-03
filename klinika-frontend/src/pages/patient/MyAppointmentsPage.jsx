import { useState } from 'react'
import { Link } from 'react-router-dom'
import { appointmentApi, portalApi, queueApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useLive } from '../../hooks/useLive.js'
import StatusBadge from '../../components/StatusBadge.jsx'
import Pagination from '../../components/Pagination.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import RescheduleDialog from './RescheduleDialog.jsx'
import ReviewDialog from './ReviewDialog.jsx'
import Stars from '../../components/Stars.jsx'
import ChatDialog from '../../components/ChatDialog.jsx'
import SurveyBlock from '../../components/SurveyBlock.jsx'
import { FollowUpsBlock } from '../../components/PatientBlocks.jsx'
import {
  formatDateTime, formatLongDate, formatMoney, formatTime, isActiveStatus, parseLocal,
} from '../../utils/format.js'
import { t, td } from '../../i18n/index.js'

const CHAT_DAYS = 7 // backenddagi ChatService.WINDOW_DAYS bilan bir xil
const CANCEL_MIN_HOURS = 2 // backenddagi app.booking.cancel-min-hours bilan bir xil

const TABS = [
  { key: 'upcoming', label: t("Kelgusi") },
  { key: 'past', label: t("O'tgan") },
]

export default function MyAppointmentsPage() {
  const [scope, setScope] = useState('upcoming')
  const [page, setPage] = useState(0)
  const [toCancel, setToCancel] = useState(null)
  const [toMove, setToMove] = useState(null)
  const [toReview, setToReview] = useState(null)
  const [reviewTick, setReviewTick] = useState(0)
  const [chatFor, setChatFor] = useState(null)
  const [notice, setNotice] = useState(null)
  const [actionError, setActionError] = useState(null)
  const { data, error, loading, reload } = useLoad(() => appointmentApi.my(scope, page), [scope, page], 'my:appointments')
  const { data: waitlist, reload: reloadWaitlist } = useLoad(() => appointmentApi.waitlist(), [], 'my:waitlist')
  const { data: board } = useLoad(() => queueApi.board().catch(() => null), [])
  const waitOf = (a) => board?.waiting?.find((e) => e.ticket === a.queueTicket)?.waitMinutes
  const { data: unreadList, reload: reloadUnread } = useLoad(() => appointmentApi.chatUnread(), [])
  // Shifokor qabulni tasdiqlasa yoki registratura o'zgartirsa, ro'yxat o'zi yangilanadi
  useLive('appointments', reload)
  useLive('chat', reloadUnread)
  const unread = Object.fromEntries((unreadList ?? []).map((u) => [u.appointmentId, u.count]))
  const canChat = (a) =>
    a.status !== 'CANCELLED' && a.status !== 'NO_SHOW' && parseLocal(a.startAt).getTime() + CHAT_DAYS * 86400000 > Date.now()

  const switchTab = (key) => {
    setScope(key)
    setPage(0)
    setNotice(null)
  }

  const canCancel = (a) =>
    isActiveStatus(a.status) && parseLocal(a.startAt) - Date.now() >= CANCEL_MIN_HOURS * 3600 * 1000

  const leaveWaitlist = async (entry) => {
    try {
      await appointmentApi.leaveWaitlist(entry.id)
      reloadWaitlist()
    } catch (err) {
      setActionError(err.message)
    }
  }

  return (
    <div className="container page">
      <div className="page-head">
        <h1>{t('Mening qabullarim')}</h1>
        <Link to="/doctors" className="btn btn-primary">
          {t('Yangi qabulga yozilish')}
        </Link>
      </div>

      {/* Baholanmagan tugagan qabul bo'lsa, qaysi tab ochiq bo'lishidan qat'i nazar, sahifa boshida so'raladi */}
      <SurveyBlock refreshKey={reviewTick} onReviewed={reload} />

      <div className="tabs" role="tablist">
        {TABS.map((tab) => (
          <button
            key={tab.key}
            type="button"
            role="tab"
            aria-selected={scope === tab.key}
            className={`tab${scope === tab.key ? ' is-active' : ''}`}
            onClick={() => switchTab(tab.key)}
          >
            {t(tab.label)}
          </button>
        ))}
      </div>

      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
      <Alert>{error?.message}</Alert>
      <Alert onClose={() => setActionError(null)}>{actionError}</Alert>

      {loading && !data ? (
        <Loading />
      ) : data?.content.length === 0 ? (
        <EmptyState title={scope === 'upcoming' ? t("Kelgusi qabullar yo'q") : t("O'tgan qabullar yo'q")}>
          {scope === 'upcoming' && <Link to="/doctors">{t('Shifokorni tanlab, qabulga yoziling')}</Link>}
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
                  {td(a.serviceName) ?? t(a.specialtyName)}
                  {a.price != null && `, ${formatMoney(a.price)}`}
                </span>
                {a.familyMemberId && <span className="person-chip">{t('Bemor')}: {a.patientName}</span>}
                {a.queueTicket && isActiveStatus(a.status) && waitOf(a) != null && (
                  <span className="muted small">{t('Taxminiy kutish vaqti')}: ≈ {waitOf(a)} {t('daqiqa')}</span>
                )}
              </div>
              <span className="appt-badges">
                {a.queueTicket && isActiveStatus(a.status) && (
                  <span className="ticket" title={t('Navbat raqamingiz')}>{a.queueTicket}</span>
                )}
                <StatusBadge status={a.status} />
              </span>
              <div className="appt-actions">
                {canCancel(a) && (
                  <>
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => setToMove(a)}>
                      {t("Ko'chirish")}
                    </button>
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => setToCancel(a)}>
                      {t('Bekor qilish')}
                    </button>
                  </>
                )}
                {isActiveStatus(a.status) && <CalendarMenu appointment={a} />}
                {(canChat(a) || unread[a.id] > 0) && (
                  <button type="button" className="btn btn-ghost btn-sm" onClick={() => setChatFor(a)}>
                    {t('Shifokorga xabar')}
                    {unread[a.id] > 0 && <span className="unread-dot" aria-label={t('yangi xabarlar')}>{unread[a.id]}</span>}
                  </button>
                )}
                {a.hasRecord && (
                  <Link to={`/my/records#visit-${a.id}`} className="btn btn-ghost btn-sm">
                    {t('Tibbiy xulosa')}
                  </Link>
                )}
                {a.status === 'COMPLETED' && (a.rating ? (
                  <span className="my-rating" title={t('Sizning bahoyingiz')}><Stars value={a.rating} size="sm" /></span>
                ) : (
                  <button type="button" className="btn btn-primary btn-sm" onClick={() => setToReview(a)}>
                    {t('Baho qoldirish')}
                  </button>
                ))}
              </div>
            </li>
          ))}
        </ul>
      )}

      {data && <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}

      {scope === 'upcoming' && data?.content.length > 0 && (
        <p className="muted small list-note">
          {t("Qabulni boshlanishidan kamida {hours} soat oldin ko'chirish yoki bekor qilish mumkin.", { hours: CANCEL_MIN_HOURS })}{' '}
          <Link to="/profile#calendar">{t("Barcha qabullarni telefon kalendariga ulash")}</Link>
        </p>
      )}

      {scope === 'upcoming' && <FollowUpsBlock />}

      {scope === 'upcoming' && waitlist?.length > 0 && (
        <section className="waitlist" aria-labelledby="waitlist-title">
          <h2 id="waitlist-title" className="h3">{t("Kutish ro'yxati")}</h2>
          <p className="muted small">{t("Bu kunlarda vaqt bo'shasa, sizga email va Telegram orqali xabar beramiz.")}</p>
          <ul className="waitlist-list">
            {waitlist.map((w) => (
              <li key={w.id}>
                <div>
                  <Link to={`/doctors/${w.doctorId}`} className="appt-title">{w.doctorName}</Link>
                  <span className="muted"> · {t(w.specialtyName)} · {formatLongDate(w.date)}</span>
                  {w.notifiedAt && <span className="badge badge-confirmed waitlist-flag">{t("Vaqt bo'shagan edi")}</span>}
                </div>
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => leaveWaitlist(w)}>
                  {t('Kutishdan chiqish')}
                </button>
              </li>
            ))}
          </ul>
        </section>
      )}


      {chatFor && (
        <ChatDialog appointment={chatFor} api={{ chat: appointmentApi.chat, sendChat: appointmentApi.sendChat }}
          onClose={() => { setChatFor(null); reloadUnread() }} onRead={reloadUnread} />
      )}

      {toReview && (
        <ReviewDialog
          appointment={toReview}
          onClose={() => setToReview(null)}
          onDone={() => {
            setToReview(null)
            setNotice(t('Rahmat! Bahoingiz qabul qilindi'))
            setReviewTick((n) => n + 1)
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
            setNotice(t("Qabul {when} ga ko'chirildi", { when: formatDateTime(updated.startAt) }))
            reload()
          }}
        />
      )}

      {toCancel && (
        <ConfirmDialog
          title={t('Qabulni bekor qilish')}
          confirmText={t('Qabulni bekor qilish')}
          danger
          onClose={() => setToCancel(null)}
          onConfirm={async () => {
            await appointmentApi.cancel(toCancel.id)
            setNotice(t('{when} dagi qabul bekor qilindi', { when: formatDateTime(toCancel.startAt) }))
            reload()
          }}
        >
          {t('{doctor} bilan {when} dagi qabul bekor qilinadi. Bu vaqtni boshqa bemor band qilishi mumkin.',
            { doctor: toCancel.doctorName, when: formatDateTime(toCancel.startAt) })}
        </ConfirmDialog>
      )}
    </div>
  )
}

/** Klinika vaqti (Toshkent, UTC+5) -> Google Calendar formati: 20261125T050000Z */
function googleTime(local) {
  return new Date(`${local.slice(0, 19)}+05:00`).toISOString().replace(/[-:]/g, '').replace(/\.\d{3}/, '')
}

/** Bitta qabulni kalendarga qo'shish: Google (havola) yoki .ics fayl (Apple, Outlook, Android). */
function CalendarMenu({ appointment: a }) {
  const [error, setError] = useState(null)
  const text = `${t('Qabul')}: ${a.doctorName}`
  const google = 'https://calendar.google.com/calendar/render?action=TEMPLATE'
    + `&text=${encodeURIComponent(text)}`
    + `&dates=${googleTime(a.startAt)}/${googleTime(a.endAt ?? a.startAt)}`
    + `&details=${encodeURIComponent([a.serviceName ?? t(a.specialtyName), `${window.location.origin}/my/appointments`].join('\n'))}`
    + `&location=${encodeURIComponent(t('BaxaMed klinikasi, Toshkent'))}`
  const ics = async () => {
    setError(null)
    try {
      await portalApi.appointmentIcs(a.id)
    } catch (err) {
      setError(err.message)
    }
  }
  return (
    <details className="cal-menu">
      <summary className="btn btn-ghost btn-sm">{t('Kalendarga')}</summary>
      <div className="cal-menu-list">
        <a href={google} target="_blank" rel="noreferrer">{t('Google Kalendar')}</a>
        <button type="button" onClick={ics}>{t('Apple, Outlook (.ics fayl)')}</button>
        {error && <span className="field-error">{error}</span>}
      </div>
    </details>
  )
}
