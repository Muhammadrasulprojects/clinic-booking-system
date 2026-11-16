import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'
import { appointmentApi, doctorApi } from '../api/endpoints.js'
import { useLoad } from '../hooks/useLoad.js'
import { useAuth } from '../auth/AuthContext.jsx'
import Avatar from '../components/Avatar.jsx'
import Alert from '../components/Alert.jsx'
import Loading from '../components/Loading.jsx'
import SlotPicker from '../components/SlotPicker.jsx'
import Stars, { RatingLine } from '../components/Stars.jsx'
import Pagination from '../components/Pagination.jsx'
import {
  DAYS_OF_WEEK, formatDateTime, formatDayMonth, formatDuration, formatMoney, formatRange,
} from '../utils/format.js'

export default function DoctorProfilePage() {
  const { id } = useParams()
  const { data: doctor, error, loading } = useLoad(() => doctorApi.get(id), [id])

  if (loading) return <Loading />
  if (error) {
    return (
      <div className="container page narrow">
        <Alert>{error.message}</Alert>
        <Link to="/doctors">Shifokorlar ro'yxatiga qaytish</Link>
      </div>
    )
  }

  const hoursByDay = Object.fromEntries(doctor.workingHours.map((w) => [w.dayOfWeek, w]))

  return (
    <div className="container page">
      <Link to="/doctors" className="back-link">
        Barcha shifokorlar
      </Link>

      <div className="profile-grid">
        <section className="profile-info">
          <div className="profile-head">
            <Avatar name={doctor.fullName} src={doctor.photoUrl} size="xl" />
            <div>
              <h1>{doctor.fullName}</h1>
              <p className="profile-spec">{doctor.specialty.name}</p>
              <p className="muted">
                {doctor.experienceYears} yillik tajriba{doctor.room && `, ${doctor.room}-xona`}
              </p>
              <RatingLine average={doctor.averageRating} count={doctor.reviewCount} />
            </div>
          </div>

          {doctor.bio && <p className="measure">{doctor.bio}</p>}

          <h2 className="h3">Ish kunlari</h2>
          <table className="hours-table">
            <tbody>
              {DAYS_OF_WEEK.map((d) => {
                const h = hoursByDay[d.key]
                return (
                  <tr key={d.key} className={h ? '' : 'is-off'}>
                    <th scope="row">{d.label}</th>
                    <td>{h ? `${h.startTime} – ${h.endTime}` : 'Dam olish kuni'}</td>
                  </tr>
                )
              })}
            </tbody>
          </table>

          {doctor.timeOff?.length > 0 && (
            <>
              <h2 className="h3">Ishlamaydigan kunlari</h2>
              <ul className="timeoff-public">
                {doctor.timeOff.map((t) => (
                  <li key={t.startDate}>{formatRange(t.startDate, t.endDate)}</li>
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
  const { data: services } = useLoad(() => doctorApi.services(doctor.id), [doctor.id])
  const [serviceId, setServiceId] = useState(null)
  const service = services?.find((s) => s.id === serviceId)

  useEffect(() => {
    if (services?.length && serviceId === null) setServiceId(services[0].id)
  }, [services, serviceId])

  const book = async () => {
    if (!user) {
      navigate('/login', { state: { from: location } })
      return
    }
    setBusy(true)
    setResult(null)
    try {
      const appointment = await appointmentApi.book(doctor.id, serviceId, chosen.startAt)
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
        Qabulga yozilish
      </h2>

      {services?.length > 0 && (
        <fieldset className="service-picker">
          <legend>Xizmat</legend>
          {services.map((s) => (
            <label key={s.id} className={`service-option${s.id === serviceId ? ' is-selected' : ''}`}>
              <input type="radio" name="service" checked={s.id === serviceId} onChange={() => setServiceId(s.id)} />
              <span className="service-name">
                {s.name}
                <small>{formatDuration(s.durationMinutes)}</small>
              </span>
              <span className="service-price">{formatMoney(s.price)}</span>
            </label>
          ))}
        </fieldset>
      )}

      <SlotPicker
        doctor={doctor}
        serviceId={serviceId}
        selected={chosen}
        refreshKey={refresh}
        onSelect={(s) => {
          setChosen(s)
          if (s) setResult(null)
        }}
      />

      {result?.tone === 'success' && (
        <Alert tone="success">
          Siz {formatDateTime(result.appointment.startAt)} ga yozildingiz
          {result.appointment.serviceName && ` (${result.appointment.serviceName})`}.{' '}
          <Link to="/my/appointments">Mening qabullarim</Link>
        </Alert>
      )}
      {result?.tone === 'error' && <Alert>{result.text}</Alert>}

      {canBook ? (
        <button type="button" className="btn btn-primary btn-block" disabled={!chosen || busy} onClick={book}>
          {busy
            ? 'Band qilinmoqda'
            : !chosen
              ? 'Vaqtni tanlang'
              : user
                ? `${formatDateTime(chosen.startAt)} ga yozilish${service ? `, ${formatMoney(service.price)}` : ''}`
                : 'Yozilish uchun tizimga kiring'}
        </button>
      ) : (
        <p className="muted small">Qabulga faqat bemor akkaunti orqali yozilish mumkin.</p>
      )}
    </aside>
  )
}

function Reviews({ doctorId, count }) {
  const [page, setPage] = useState(0)
  const { data } = useLoad(() => doctorApi.reviews(doctorId, page), [doctorId, page])
  if (!count) return null

  return (
    <section className="reviews" aria-labelledby="reviews-title">
      <h2 id="reviews-title" className="h3">
        Bemorlar fikri
      </h2>
      <ul className="review-list">
        {data?.content.map((r) => (
          <li key={r.id}>
            <div className="review-head">
              <Stars value={r.rating} size="sm" />
              <strong>{r.authorName}</strong>
              <span className="muted small">{formatDayMonth(r.createdAt)}</span>
            </div>
            {r.comment && <p>{r.comment}</p>}
          </li>
        ))}
      </ul>
      {data && <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}
    </section>
  )
}
