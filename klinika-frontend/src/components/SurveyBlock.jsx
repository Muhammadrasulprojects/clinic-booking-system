import { useState } from 'react'
import { appointmentApi } from '../api/endpoints.js'
import { useLoad } from '../hooks/useLoad.js'
import Alert from './Alert.jsx'
import { formatDateTime } from '../utils/format.js'
import { t } from '../i18n/index.js'

/** Qabuldan keyin: "Klinikamizni tavsiya qilarmidingiz?" 0–10 baho. Eng ko'pi bilan 3 ta baholanmagan qabul ko'rsatiladi. */
export default function SurveyBlock() {
  const { data, reload } = useLoad(() => appointmentApi.surveys(), [])
  const [thanks, setThanks] = useState(false)
  if (!data?.length && !thanks) return null

  return (
    <section className="waitlist survey" aria-labelledby="survey-title">
      {thanks && <Alert tone="success" onClose={() => setThanks(false)}>{t('Rahmat! Fikringiz bizga yordam beradi.')}</Alert>}
      {data?.slice(0, 3).map((s) => (
        <SurveyItem key={s.appointmentId} item={s} onDone={() => { setThanks(true); reload() }} />
      ))}
    </section>
  )
}

function SurveyItem({ item, onDone }) {
  const [score, setScore] = useState(null)
  const [comment, setComment] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const submit = async () => {
    setBusy(true)
    setError(null)
    try {
      await appointmentApi.submitSurvey(item.appointmentId, score, comment.trim() || null)
      onDone()
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <div className="survey-item">
      <h2 id="survey-title" className="h3">{t('Qabul qanday o\'tdi?')}</h2>
      <p className="muted small">
        {item.doctorName}, {formatDateTime(item.startAt)}. {t("Klinikamizni do'stlaringizga tavsiya qilarmidingiz? (0 — aslo, 10 — albatta)")}
      </p>
      <div className="score-row" role="radiogroup" aria-label={t('Baho')}>
        {Array.from({ length: 11 }, (_, n) => (
          <button key={n} type="button" role="radio" aria-checked={score === n}
            className={`score-btn${score === n ? ' is-active' : ''}`} onClick={() => setScore(n)}>{n}</button>
        ))}
      </div>
      {score !== null && (
        <>
          <textarea rows={2} maxLength={1000} value={comment} onChange={(e) => setComment(e.target.value)}
            placeholder={score <= 6 ? t('Nima yoqmadi? Nimani yaxshilashimiz mumkin?') : t('Izoh (ixtiyoriy)')}
            aria-label={t('Izoh')} />
          <Alert>{error}</Alert>
          <div><button type="button" className="btn btn-primary btn-sm" disabled={busy} onClick={submit}>{t('Yuborish')}</button></div>
        </>
      )}
    </div>
  )
}
