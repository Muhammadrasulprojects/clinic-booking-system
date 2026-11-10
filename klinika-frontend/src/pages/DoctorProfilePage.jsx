import { useEffect, useMemo, useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'
import { appointmentApi, doctorApi } from '../api/endpoints.js'
import { useLoad } from '../hooks/useLoad.js'
import { useAuth } from '../auth/AuthContext.jsx'
import Avatar from '../components/Avatar.jsx'
import Alert from '../components/Alert.jsx'
import Loading from '../components/Loading.jsx'
import {
  DAYS_OF_WEEK, addDays, dayKey, formatDateTime, formatLongDate, formatTime, toISODate, weekdayShort,
} from '../utils/format.js'

const DAYS_SHOWN = 14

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
                {doctor.experienceYears} yillik tajriba, bitta qabul {doctor.slotMinutes} daqiqa
              </p>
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
        </section>

        <BookingPanel doctor={doctor} workingDays={new Set(Object.keys(hoursByDay))} />
      </div>
    </div>
  )
}

function BookingPanel({ doctor, workingDays }) {
  const { user } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()

  const days = useMemo(() => {
    const today = new Date()
    today.setHours(0, 0, 0, 0)
    return Array.from({ length: DAYS_SHOWN }, (_, i) => addDays(today, i))
  }, [])

  const firstWorking = days.find((d) => workingDays.has(dayKey(d)))
  const [date, setDate] = useState(firstWorking ? toISODate(firstWorking) : null)
  const [chosen, setChosen] = useState(null)
  const [refresh, setRefresh] = useState(0)
  const [result, setResult] = useState(null) // { tone, text, appointment }
  const [busy, setBusy] = useState(false)

  const { data: slots, loading } = useLoad(
    () => (date ? doctorApi.slots(doctor.id, date) : Promise.resolve([])),
    [doctor.id, date, refresh],
  )

  useEffect(() => setChosen(null), [date])

  const morning = (slots ?? []).filter((s) => Number(formatTime(s.startAt).slice(0, 2)) < 12)
  const afternoon = (slots ?? []).filter((s) => Number(formatTime(s.startAt).slice(0, 2)) >= 12)

  const book = async () => {
    if (!user) {
      navigate('/login', { state: { from: location } })
      return
    }
    setBusy(true)
    setResult(null)
    try {
      const appointment = await appointmentApi.book(doctor.id, chosen.startAt)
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

      <div className="date-strip" role="listbox" aria-label="Kunni tanlang">
        {days.map((d) => {
          const iso = toISODate(d)
          const works = workingDays.has(dayKey(d))
          return (
            <button
              key={iso}
              type="button"
              role="option"
              aria-selected={date === iso}
              className={`date-chip${date === iso ? ' is-selected' : ''}`}
              disabled={!works}
              onClick={() => setDate(iso)}
            >
              <span className="date-chip-wd">{weekdayShort(d)}</span>
              <span className="date-chip-day">{d.getDate()}</span>
            </button>
          )
        })}
      </div>

      {date && <p className="booking-date">{formatLongDate(date)}</p>}

      {!date ? (
        <p className="muted">Yaqin ikki haftada shifokorning ish kunlari yo'q.</p>
      ) : loading && !slots ? (
        <Loading text="Bo'sh vaqtlar yuklanmoqda" />
      ) : slots.length === 0 ? (
        <p className="muted">Bu kunda bo'sh vaqt qolmagan. Boshqa kunni tanlang.</p>
      ) : (
        <div className={loading ? 'is-refreshing' : ''}>
          {[['Ertalab', morning], ['Tushdan keyin', afternoon]].map(([label, list]) =>
            list.length === 0 ? null : (
              <div key={label} className="slot-group">
                <p className="slot-group-title">{label}</p>
                <div className="slots">
                  {list.map((s) => (
                    <button
                      key={s.startAt}
                      type="button"
                      className={`slot${chosen?.startAt === s.startAt ? ' is-selected' : ''}`}
                      aria-pressed={chosen?.startAt === s.startAt}
                      onClick={() => {
                        setChosen(s)
                        setResult(null)
                      }}
                    >
                      {formatTime(s.startAt)}
                    </button>
                  ))}
                </div>
              </div>
            ),
          )}
        </div>
      )}

      {result?.tone === 'success' && (
        <Alert tone="success">
          Siz {formatDateTime(result.appointment.startAt)} ga yozildingiz.{' '}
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
                ? `${formatDateTime(chosen.startAt)} ga yozilish`
                : 'Yozilish uchun tizimga kiring'}
        </button>
      ) : (
        <p className="muted small">Qabulga faqat bemor akkaunti orqali yozilish mumkin.</p>
      )}
    </aside>
  )
}
