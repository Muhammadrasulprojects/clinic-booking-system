import { t } from '../i18n/index.js'
import { useEffect, useState } from 'react'
import { useLoad } from '../hooks/useLoad.js'
import Loading from './Loading.jsx'
import Alert from './Alert.jsx'
import { DAYS_OF_WEEK } from '../utils/format.js'

const emptyWeek = () =>
  Object.fromEntries(DAYS_OF_WEEK.map((d) => [d.key, { enabled: false, startTime: '09:00', endTime: '18:00' }]))

/**
 * Haftalik ish jadvalini tahrirlash. Shifokor o'zi uchun ham, admin istalgan shifokor uchun ham ishlatadi:
 * farqi faqat api obyektida ({ schedule(), saveSchedule(days) }).
 */
export default function ScheduleEditor({ api, requestMode = false, onSaved }) {
  const { data, error, loading } = useLoad(() => api.schedule(), [])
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
      await api.saveSchedule(days)
      setMessage({
        tone: 'success',
        text: requestMode
          ? t("So'rov administratorga yuborildi. Tasdiqlangach jadval o'zgaradi, hozircha eskisi amal qiladi.")
          : t("Ish jadvali saqlandi. Bemorlar yangi vaqtlarni darhol ko'radi."),
      })
      onSaved?.()
    } catch (err) {
      setMessage({ tone: 'error', text: err.message })
    } finally {
      setBusy(false)
    }
  }

  if (loading) return <Loading />

  return (
    <form onSubmit={save}>
      <Alert>{error?.message}</Alert>
      <ul className="schedule">
        {DAYS_OF_WEEK.map((d) => {
          const row = week[d.key]
          return (
            <li key={d.key} className={`schedule-row${row.enabled ? '' : ' is-off'}`}>
              <label className="checkbox schedule-day">
                <input type="checkbox" checked={row.enabled} onChange={(e) => change(d.key, { enabled: e.target.checked })} />
                {t(d.label)}
              </label>
              {row.enabled ? (
                <div className="schedule-times">
                  <input type="time" aria-label={t("{0}, boshlanish", { 0: d.label })} value={row.startTime} step={300}
                    onChange={(e) => change(d.key, { startTime: e.target.value })} required />
                  <span aria-hidden="true">–</span>
                  <input type="time" aria-label={t("{0}, tugash", { 0: d.label })} value={row.endTime} step={300}
                    onChange={(e) => change(d.key, { endTime: e.target.value })} required />
                </div>
              ) : (
                <span className="muted">{t("Dam olish kuni")}</span>
              )}
            </li>
          )
        })}
      </ul>
      {message && <Alert tone={message.tone}>{message.text}</Alert>}
      <button type="submit" className="btn btn-primary" disabled={busy}>
        {busy ? t("Yuborilmoqda") : requestMode ? t("Administratorga so'rov yuborish") : t("Jadvalni saqlash")}
      </button>
    </form>
  )
}
