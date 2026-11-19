import { useEffect, useMemo, useState } from 'react'
import { appointmentApi, doctorApi } from '../api/endpoints.js'
import { t } from '../i18n/index.js'
import Alert from './Alert.jsx'
import { useLoad } from '../hooks/useLoad.js'
import Loading from './Loading.jsx'
import { addDays, dayKey, formatLongDate, formatTime, isInRanges, toISODate, weekdayShort } from '../utils/format.js'

const DAYS_SHOWN = 14

/**
 * Kun va bo'sh vaqtni tanlash. Qabulga yozilishda ham, qabulni ko'chirishda ham ishlatiladi.
 * doctor: profil javobi (workingHours va timeOff bilan). serviceId: bo'sh vaqtlar shu xizmat davomiyligiga qarab
 * hisoblanadi. refreshKey o'zgarsa, slotlar qayta yuklanadi.
 * waitlist: band kunda "vaqt bo'shasa xabar bering" tugmasini ko'rsatish (faqat kirgan bemor uchun).
 */
export default function SlotPicker({ doctor, serviceId, selected, onSelect, refreshKey = 0, waitlist = false }) {
  const workingDays = useMemo(() => new Set(doctor.workingHours.map((w) => w.dayOfWeek)), [doctor])

  const days = useMemo(() => {
    const today = new Date()
    today.setHours(0, 0, 0, 0)
    return Array.from({ length: DAYS_SHOWN }, (_, i) => addDays(today, i))
  }, [])

  const isOpen = (d) => workingDays.has(dayKey(d)) && !isInRanges(toISODate(d), doctor.timeOff)
  const firstOpen = days.find(isOpen)
  const [date, setDate] = useState(firstOpen ? toISODate(firstOpen) : null)

  const { data: slots, loading } = useLoad(
    () => (date ? doctorApi.slots(doctor.id, date, serviceId) : Promise.resolve([])),
    [doctor.id, date, serviceId, refreshKey],
  )

  // Kun almashsa, oldin tanlangan vaqt bekor bo'ladi
  // Xizmat almashsa ham: boshqa davomiylikda o'sha vaqt sig'masligi mumkin
  useEffect(() => onSelect(null), [date, serviceId]) // eslint-disable-line react-hooks/exhaustive-deps

  // Kutish ro'yxati: { [sana]: 'joined' | xato matni }
  const [waiting, setWaiting] = useState({})
  const [joining, setJoining] = useState(false)
  const joinWaitlist = async () => {
    setJoining(true)
    try {
      await appointmentApi.joinWaitlist(doctor.id, date)
      setWaiting((w) => ({ ...w, [date]: 'joined' }))
    } catch (err) {
      // 409: bu kunga allaqachon yozilgan, bu ham "yozilgan" holat
      setWaiting((w) => ({ ...w, [date]: err.status === 409 ? 'joined' : err.message }))
    } finally {
      setJoining(false)
    }
  }

  const hour = (s) => Number(formatTime(s.startAt).slice(0, 2))
  const groups = [
    [t('Ertalab'), (slots ?? []).filter((s) => hour(s) < 12)],
    [t('Tushdan keyin'), (slots ?? []).filter((s) => hour(s) >= 12)],
  ]

  return (
    <div className="slot-picker">
      <div className="date-strip" role="listbox" aria-label={t('Kunni tanlang')}>
        {days.map((d) => {
          const iso = toISODate(d)
          return (
            <button
              key={iso}
              type="button"
              role="option"
              aria-selected={date === iso}
              className={`date-chip${date === iso ? ' is-selected' : ''}`}
              disabled={!isOpen(d)}
              title={isInRanges(iso, doctor.timeOff) ? t("Shifokor bu kuni ishlamaydi") : undefined}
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
        <p className="muted">{t("Yaqin ikki haftada shifokorning ish kunlari yo'q.")}</p>
      ) : loading && !slots ? (
        <Loading text={t("Bo'sh vaqtlar yuklanmoqda")} />
      ) : slots.length === 0 ? (
        <div className="no-slots">
          <p className="muted">{t("Bu kunda bo'sh vaqt qolmagan. Boshqa kunni tanlang.")}</p>
          {waitlist && (waiting[date] === 'joined' ? (
            <Alert tone="success">
              {t("Siz kutish ro'yxatidasiz. Shu kunda vaqt bo'shasa, email va Telegram orqali xabar beramiz.")}
            </Alert>
          ) : (
            <>
              <Alert>{waiting[date]}</Alert>
              <button type="button" className="btn btn-ghost btn-sm" disabled={joining} onClick={joinWaitlist}>
                {joining ? t('Yozilmoqda') : t("Vaqt bo'shasa, xabar bering")}
              </button>
            </>
          ))}
        </div>
      ) : (
        <div className={loading ? 'is-refreshing' : ''}>
          {groups.map(([label, list]) =>
            list.length === 0 ? null : (
              <div key={label} className="slot-group">
                <p className="slot-group-title">{label}</p>
                <div className="slots">
                  {list.map((s) => (
                    <button
                      key={s.startAt}
                      type="button"
                      className={`slot${selected?.startAt === s.startAt ? ' is-selected' : ''}`}
                      aria-pressed={selected?.startAt === s.startAt}
                      onClick={() => onSelect(s)}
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
    </div>
  )
}
