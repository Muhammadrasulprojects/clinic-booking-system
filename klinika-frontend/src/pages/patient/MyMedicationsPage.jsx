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

  const toggle = async (plan) => {
    setActionError(null)
    try {
      await appointmentApi.setMedication(plan.id, !plan.enabled)
      reload()
    } catch (err) {
      setActionError(err.message)
    }
  }

  const active = (data ?? []).filter((p) => p.endDate >= today)
  const finished = (data ?? []).filter((p) => p.endDate < today)

  return (
    <div className="container page narrow">
      <RecordsTabs />
      <div className="page-head"><h1>{t('Dori eslatmasi')}</h1></div>
      <p className="muted measure">
        {t("Shifokor retseptga dori ichish jadvalini kiritgan bo'lsa, ichish vaqtida Telegram'ga eslatma keladi. Xohlagan dori eslatmasini o'chirib qo'yishingiz mumkin.")}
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
            {active.map((p) => <Plan key={p.id} plan={p} today={today} onToggle={toggle} />)}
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

function Plan({ plan, today, onToggle }) {
  const finished = plan.endDate < today
  const left = Math.max(0, Math.round((new Date(plan.endDate) - new Date(today)) / 86400000) + 1)
  return (
    <li className={`med${finished || !plan.enabled ? ' is-off' : ''}`}>
      <div>
        <strong>{plan.drugName}</strong>{plan.dosage && <span className="muted"> · {plan.dosage}</span>}
        <div className="med-times">{plan.times.map((time) => <span key={time} className="chip">{time}</span>)}</div>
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
