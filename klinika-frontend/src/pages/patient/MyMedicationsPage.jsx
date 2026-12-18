import { useState } from 'react'
import { Link } from 'react-router-dom'
import { appointmentApi, profileApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import RecordsTabs from '../../components/RecordsTabs.jsx'
import { formatDayMonth, toISODate } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/** Dori ichish eslatmalari: shifokor retseptda "kuniga N mahal, M kun" yozganda o'zi paydo bo'ladi. */
export default function MyMedicationsPage() {
  const { data, error, loading, reload } = useLoad(() => appointmentApi.medications(), [], 'my:medications')
  const { data: tg } = useLoad(() => profileApi.telegram(), [])
  const [actionError, setActionError] = useState(null)
  const today = toISODate(new Date())

  // 16.10: "Ichdim" belgilari darhol ko'rinadi (server javobi kelguncha kutilmaydi), xato bo'lsa qaytariladi
  const [overrides, setOverrides] = useState({})
  const plans = (data ?? []).map((p) => (overrides[p.id] ? { ...p, ...overrides[p.id] } : p))

  const markIntake = async (plan, time) => {
    setActionError(null)
    const before = plan.takenToday ?? []
    const taken = !before.includes(time)
    const takenToday = taken ? [...before, time].sort() : before.filter((x) => x !== time)
    setOverrides((o) => ({ ...o, [plan.id]: { takenToday, takenTotal: (plan.takenTotal ?? 0) + (taken ? 1 : -1) } }))
    try {
      const saved = await appointmentApi.markIntake(plan.id, today, time, taken)
      setOverrides((o) => ({ ...o, [plan.id]: saved }))
    } catch (err) {
      setOverrides((o) => ({ ...o, [plan.id]: undefined }))
      setActionError(err.message)
    }
  }

  const toggle = async (plan) => {
    setActionError(null)
    try {
      const saved = await appointmentApi.setMedication(plan.id, !plan.enabled)
      setOverrides((o) => ({ ...o, [plan.id]: saved }))
      reload()
    } catch (err) {
      setActionError(err.message)
    }
  }

  const active = plans.filter((p) => p.endDate >= today)
  const finished = plans.filter((p) => p.endDate < today)

  return (
    <div className="container page narrow">
      <RecordsTabs />
      <div className="page-head"><h1>{t('Dorilar')}</h1></div>
      <p className="muted measure">
        {t("Shifokor yozgan dorilar va ichish vaqtlari. Dorini ichganingizda vaqtini bosib belgilang. Vaqti kelganda Telegram'ga eslatma keladi, kerak bo'lmasa o'chirib qo'yishingiz mumkin.")}
      </p>
      {tg && tg.available && !tg.linked && (
        <Alert tone="info">
          {t("Eslatmalar Telegram orqali yuboriladi. Telegram ulanmagan:")} <Link to="/profile">{t('Profilda ulang')}</Link>
        </Alert>
      )}
      <Alert>{error?.message}</Alert>
      <Alert onClose={() => setActionError(null)}>{actionError}</Alert>

      {loading && !data ? <Loading /> : data?.length === 0 ? (
        <EmptyState title={t("Dori eslatmalari yo'q")}>{t("Shifokor jadval bilan retsept yozganda, u shu yerda paydo bo'ladi.")}</EmptyState>
      ) : data && (
        <>
          <ul className="med-list">
            {active.map((p) => <Plan key={p.id} plan={p} today={today} onToggle={toggle} onIntake={markIntake} />)}
          </ul>
          {finished.length > 0 && (
            <>
              <h2 className="h3">{t('Yakunlangan')}</h2>
              <ul className="med-list">{finished.map((p) => <Plan key={p.id} plan={p} today={today} onToggle={toggle} />)}</ul>
            </>
          )}
        </>
      )}
    </div>
  )
}

function Plan({ plan, today, onToggle, onIntake }) {
  const finished = plan.endDate < today
  const started = plan.startDate <= today
  const left = Math.max(0, Math.round((new Date(plan.endDate) - new Date(today)) / 86400000) + 1)
  const taken = plan.takenToday ?? []
  return (
    <li className={`med${finished || !plan.enabled ? ' is-off' : ''}`}>
      <div>
        <strong>{plan.drugName}</strong>{plan.dosage && <span className="muted"> · {plan.dosage}</span>}
        {!finished && started && onIntake ? (
          <div className="med-times" role="group" aria-label={t('Bugungi dozalar')}>
            {plan.times.map((time) => {
              const done = taken.includes(time)
              return (
                <button key={time} type="button" className={`chip intake${done ? ' is-done' : ''}`} aria-pressed={done}
                  title={done ? t('Belgini olib tashlash') : t('Ichdim deb belgilash')} onClick={() => onIntake(plan, time)}>
                  {done ? '✓ ' : ''}{time}
                </button>
              )
            })}
          </div>
        ) : (
          <div className="med-times">{plan.times.map((time) => <span key={time} className="chip">{time}</span>)}</div>
        )}
        {plan.dueTotal > 0 && (
          <div className="small med-progress">
            {t('Ichilgan: {0} / {1} doza', { 0: plan.takenTotal, 1: plan.dueTotal })}
          </div>
        )}
        <div className="muted small">
          {plan.personName} · {formatDayMonth(plan.startDate)} – {formatDayMonth(plan.endDate)}
          {!finished && ` · ${t('{n} kun qoldi', { n: left })}`}
        </div>
      </div>
      {!finished && (
        <button type="button" className="btn btn-ghost btn-sm" onClick={() => onToggle(plan)}>
          {plan.enabled ? t("Eslatmani o'chirish") : t('Eslatmani yoqish')}
        </button>
      )}
    </li>
  )
}
