import { useEffect, useState } from 'react'
import { doctorPanelApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import { DAYS_OF_WEEK } from '../../utils/format.js'
import TimeOffSection from './TimeOffSection.jsx'

const emptyWeek = () =>
  Object.fromEntries(DAYS_OF_WEEK.map((d) => [d.key, { enabled: false, startTime: '09:00', endTime: '18:00' }]))

export default function SchedulePage() {
  const { data, error, loading } = useLoad(() => doctorPanelApi.schedule(), [])
  const [week, setWeek] = useState(emptyWeek)
  const [message, setMessage] = useState(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (!data) return
    const next = emptyWeek()
    data.forEach((d) => (next[d.dayOfWeek] = { enabled: true, startTime: d.startTime, endTime: d.endTime }))
    setWeek(next)
  }, [data])

  const change = (key, patch) => {
    setWeek((w) => ({ ...w, [key]: { ...w[key], ...patch } }))
    setMessage(null)
  }

  const save = async (e) => {
    e.preventDefault()
    setBusy(true)
    setMessage(null)
    const days = DAYS_OF_WEEK.filter((d) => week[d.key].enabled).map((d) => ({
      dayOfWeek: d.key,
      startTime: week[d.key].startTime,
      endTime: week[d.key].endTime,
    }))
    try {
      await doctorPanelApi.saveSchedule(days)
      setMessage({ tone: 'success', text: 'Ish jadvali saqlandi. Bemorlar yangi vaqtlarni darhol ko\'radi.' })
    } catch (err) {
      setMessage({ tone: 'error', text: err.message })
    } finally {
      setBusy(false)
    }
  }

  if (loading) return <Loading />

  return (
    <div className="container page narrow">
      <h1>Ish jadvali</h1>
      <p className="muted measure">
        Qaysi kunlari va soat nechadan nechagacha ishlashingizni belgilang. Bemorlar faqat shu vaqt oralig'idagi bo'sh
        vaqtlarga yoziladi. Allaqachon band qilingan qabullar o'zgarmaydi.
      </p>
      <Alert>{error?.message}</Alert>

      <form className="panel" onSubmit={save}>
        <ul className="schedule">
          {DAYS_OF_WEEK.map((d) => {
            const row = week[d.key]
            return (
              <li key={d.key} className={`schedule-row${row.enabled ? '' : ' is-off'}`}>
                <label className="checkbox schedule-day">
                  <input type="checkbox" checked={row.enabled} onChange={(e) => change(d.key, { enabled: e.target.checked })} />
                  {d.label}
                </label>
                {row.enabled ? (
                  <div className="schedule-times">
                    <input type="time" aria-label={`${d.label}, boshlanish`} value={row.startTime} step={300}
                      onChange={(e) => change(d.key, { startTime: e.target.value })} required />
                    <span aria-hidden="true">–</span>
                    <input type="time" aria-label={`${d.label}, tugash`} value={row.endTime} step={300}
                      onChange={(e) => change(d.key, { endTime: e.target.value })} required />
                  </div>
                ) : (
                  <span className="muted">Dam olish kuni</span>
                )}
              </li>
            )
          })}
        </ul>
        {message && <Alert tone={message.tone}>{message.text}</Alert>}
        <button type="submit" className="btn btn-primary" disabled={busy}>
          {busy ? 'Saqlanmoqda' : 'Jadvalni saqlash'}
        </button>
      </form>

      <TimeOffSection />
    </div>
  )
}
