import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'
import { adminApi, appointmentApi, doctorApi, familyApi } from '../api/endpoints.js'
import { t, td } from '../i18n/index.js'
import { useLoad } from '../hooks/useLoad.js'
import { useAuth } from '../auth/AuthContext.jsx'
import Avatar from '../components/Avatar.jsx'
import Alert from '../components/Alert.jsx'
import Loading from '../components/Loading.jsx'
import SlotPicker from '../components/SlotPicker.jsx'
import ConfirmDialog from '../components/ConfirmDialog.jsx'
import Stars, { RatingLine } from '../components/Stars.jsx'
import Pagination from '../components/Pagination.jsx'
import {
  DAYS_OF_WEEK, experience, formatDateTime, formatDayMonth, formatDuration, formatMoney, formatRange,
} from '../utils/format.js'

export default function DoctorProfilePage() {
  const { id } = useParams()
  const { data: doctor, error, loading } = useLoad(() => doctorApi.get(id), [id], 'doctor')

  if (loading) return <Loading />
  if (error) {
    return (
      <div className="container page narrow">
        <Alert>{error.message}</Alert>
        <Link to="/doctors">{t("Shifokorlar ro'yxatiga qaytish")}</Link>
      </div>
    )
  }

  const hoursByDay = Object.fromEntries(doctor.workingHours.map((w) => [w.dayOfWeek, w]))

  return (
    <div className="container page">
      <Link to="/doctors" className="back-link">
        {t('Barcha shifokorlar')}
      </Link>

      <div className="profile-grid">
        <section className="profile-info">
          <div className="profile-head">
            <Avatar name={doctor.fullName} src={doctor.photoUrl} size="xl" />
            <div>
              <h1>{doctor.fullName}</h1>
              <p className="profile-spec">{t(doctor.specialty.name)}</p>
              <p className="muted">
                {experience(doctor.experienceYears)}{doctor.room && `, ${t('{room}-xona', { room: doctor.room })}`}
              </p>
              <RatingLine average={doctor.averageRating} count={doctor.reviewCount} />
            </div>
          </div>

          {doctor.bio && <p className="measure">{td(doctor.bio)}</p>}

          <h2 className="h3">{t('Ish kunlari')}</h2>
          <table className="hours-table">
            <tbody>
              {DAYS_OF_WEEK.map((d) => {
                const h = hoursByDay[d.key]
                return (
                  <tr key={d.key} className={h ? '' : 'is-off'}>
                    <th scope="row">{t(d.label)}</th>
                    <td>{h ? `${h.startTime} – ${h.endTime}` : t('Dam olish kuni')}</td>
                  </tr>
                )
              })}
            </tbody>
          </table>

          {doctor.timeOff?.length > 0 && (
            <>
              <h2 className="h3">{t('Ishlamaydigan kunlari')}</h2>
              <ul className="timeoff-public">
                {doctor.timeOff.map((off) => (
                  <li key={off.startDate}>{formatRange(off.startDate, off.endDate)}</li>
                ))}
              </ul>
            </>
          )}

          <Reviews doctorId={doctor.id} count={doctor.reviewCount} />
        </section>

        <BookingPanel doctor={doctor} />
      </div>
    </div>
  )
}

function BookingPanel({ doctor }) {
  const { user } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [chosen, setChosen] = useState(null)
  const [refresh, setRefresh] = useState(0)
  const [result, setResult] = useState(null) // { tone, text, appointment }
  const [busy, setBusy] = useState(false)
  const { data: services } = useLoad(() => doctorApi.services(doctor.id), [doctor.id], 'doctor:services')
  const [serviceId, setServiceId] = useState(null)
  const service = services?.find((s) => s.id === serviceId)

  useEffect(() => {
    if (services?.length && serviceId === null) setServiceId(services[0].id)
  }, [services, serviceId])

  // Kim uchun yozilmoqda: bemorning o'zi ('') yoki oila a'zosi
  const isPatient = user?.role === 'PATIENT'
  const { data: family } = useLoad(() => (isPatient ? familyApi.list() : Promise.resolve([])), [isPatient])
  const [memberId, setMemberId] = useState('')

  const book = async () => {
    if (!user) {
      navigate('/login', { state: { from: location } })
      return
    }
    setBusy(true)
    setResult(null)
    try {
      const appointment = await appointmentApi.book(doctor.id, serviceId, chosen.startAt, memberId ? Number(memberId) : null)
      setResult({ tone: 'success', appointment })
      setChosen(null)
    } catch (err) {
      setResult({ tone: 'error', text: err.message })
      if (err.status === 409) setChosen(null)
    } finally {
      setBusy(false)
      setRefresh((r) => r + 1)
    }
  }

  const canBook = !user || user.role === 'PATIENT'

  return (
    <aside className="booking" aria-labelledby="booking-title">
      <h2 id="booking-title" className="h3">
        {t('Qabulga yozilish')}
      </h2>

      {services?.length > 0 && (
        <fieldset className="service-picker">
          <legend>{t('Xizmat')}</legend>
          {services.map((s) => (
            <label key={s.id} className={`service-option${s.id === serviceId ? ' is-selected' : ''}`}>
              <input type="radio" name="service" checked={s.id === serviceId} onChange={() => setServiceId(s.id)} />
              <span className="service-name">
                {td(s.name)}
                <small>{formatDuration(s.durationMinutes)}</small>
              </span>
              <span className="service-price">{formatMoney(s.price)}</span>
            </label>
          ))}
        </fieldset>
      )}

      {isPatient && (
        <div className="field">
          <label htmlFor="book-for">{t('Kim uchun')}</label>
          {family?.length > 0 ? (
            <select id="book-for" value={memberId} onChange={(e) => setMemberId(e.target.value)}>
              <option value="">{t("O'zim uchun")} ({user.fullName})</option>
              {family.map((m) => (
                <option key={m.id} value={m.id}>{m.fullName}</option>
              ))}
            </select>
          ) : (
            <p className="muted small book-for-hint">
              {t("O'zingiz uchun.")} <Link to="/profile#family">{t("Farzand yoki yaqiningizni qo'shish")}</Link>
            </p>
          )}
        </div>
      )}

      <SlotPicker
        doctor={doctor}
        serviceId={serviceId}
        waitlist={isPatient}
        selected={chosen}
        refreshKey={refresh}
        onSelect={(s) => {
          setChosen(s)
          if (s) setResult(null)
        }}
      />

      {result?.tone === 'success' && (
        <Alert tone="success">
          {result.appointment.familyMemberId
            ? t('{name} {when} ga yozildi', { name: result.appointment.patientName, when: formatDateTime(result.appointment.startAt) })
            : t('Siz {when} ga yozildingiz', { when: formatDateTime(result.appointment.startAt) })}
          {result.appointment.serviceName && ` (${td(result.appointment.serviceName)})`}.{' '}
          <Link to="/my/appointments">{t('Mening qabullarim')}</Link>
        </Alert>
      )}
      {result?.tone === 'error' && <Alert>{result.text}</Alert>}

      {canBook ? (
        <button type="button" className="btn btn-primary btn-block" disabled={!chosen || busy} onClick={book}>
          {busy
            ? t('Band qilinmoqda')
            : !chosen
              ? t('Vaqtni tanlang')
              : user
                ? `${t('{when} ga yozilish', { when: formatDateTime(chosen.startAt) })}${service ? `, ${formatMoney(service.price)}` : ''}`
                : t('Yozilish uchun tizimga kiring')}
        </button>
      ) : (
        <p className="muted small">{t('Qabulga faqat bemor akkaunti orqali yozilish mumkin.')}</p>
      )}
    </aside>
  )
}

function Reviews({ doctorId, count }) {
  const { user } = useAuth()
  const [page, setPage] = useState(0)
  const { data, reload } = useLoad(() => doctorApi.reviews(doctorId, page), [doctorId, page], 'doctor:reviews')

  const [toRemove, setToRemove] = useState(null)

  if (!count) return null

  return (
    <section className="reviews" aria-labelledby="reviews-title">
      <h2 id="reviews-title" className="h3">
        {t('Bemorlar fikri')}
      </h2>
      <ul className="review-list">
        {data?.content.map((r) => (
          <li key={r.id}>
            <div className="review-head">
              <Stars value={r.rating} size="sm" />
              <strong>{r.authorName}</strong>
              <span className="muted small">{formatDayMonth(r.createdAt)}</span>
              {user?.role === 'ADMIN' && (
                <button type="button" className="btn btn-ghost btn-sm text-danger review-remove" onClick={() => setToRemove(r)}>
                  {t("O'chirish")}
                </button>
              )}
            </div>
            {r.comment && <p>{r.comment}</p>}
          </li>
        ))}
      </ul>
      {data && <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}

      {toRemove && (
        <ConfirmDialog
          title={t("Izohni o'chirish")}
          confirmText={t("O'chirish")}
          danger
          onClose={() => setToRemove(null)}
          onConfirm={async () => {
            await adminApi.deleteReview(toRemove.id)
            reload()
          }}
        >
          {t("{0} qoldirgan izoh va baho o'chiriladi, shifokor reytingi qayta hisoblanadi.", { 0: toRemove.authorName })}
        </ConfirmDialog>
      )}
    </section>
  )
}
