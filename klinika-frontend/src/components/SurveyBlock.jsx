import { useState } from 'react'
import { appointmentApi } from '../api/endpoints.js'
import { useLoad } from '../hooks/useLoad.js'
import Alert from './Alert.jsx'
import StarPicker from './StarPicker.jsx'
import { formatDateTime } from '../utils/format.js'
import { t, td } from '../i18n/index.js'

const HIDE_KEY = 'klinika.survey.later'

function hiddenIds() {
  try {
    return JSON.parse(localStorage.getItem(HIDE_KEY) || '[]')
  } catch {
    return []
  }
}

function hide(id) {
  try {
    localStorage.setItem(HIDE_KEY, JSON.stringify([...hiddenIds(), id].slice(-50)))
  } catch { /* xususiy rejim: shu sahifa ochiq turguncha yashirinadi */ }
}

/**
 * Qabuldan keyingi so'rov. Har bir tugagan qabul uchun: "Qabul qanday o'tdi?" (shifokorga 1–5 yulduz).
 * "Klinikamizni do'stlaringizga tavsiya qilarmidingiz?" savoli esa bemorga faqat bir marta, birinchi
 * qabulidan keyin beriladi (server askClinic bilan belgilaydi). Sahifani band qilmasligi uchun bir vaqtda bitta kartochka.
 */
export default function SurveyBlock({ refreshKey, onReviewed }) {
  const { data, reload } = useLoad(() => appointmentApi.surveys(), [refreshKey])
  const [thanks, setThanks] = useState(false)
  const [later, setLater] = useState(hiddenIds)
  const open = (data ?? []).filter((s) => !later.includes(s.appointmentId))
  const items = open.slice(0, 1)
  if (!items.length && !thanks) return null

  return (
    <section className="waitlist survey" aria-label={t("Qabulni baholash")}>
      {thanks && <Alert tone="success" onClose={() => setThanks(false)}>{t('Rahmat! Fikringiz bizga yordam beradi.')}</Alert>}
      {items.map((s) => (
        <SurveyItem key={s.appointmentId} item={s}
          onLater={() => { hide(s.appointmentId); setLater((ids) => [...ids, s.appointmentId]) }}
          onDone={() => { setThanks(true); reload(); onReviewed?.() }} />
      ))}
      {open.length > 1 && <p className="muted small survey-more">{t("Yana {0} ta qabul baholanmagan", { 0: open.length - 1 })}</p>}
    </section>
  )
}

function SurveyItem({ item, onDone, onLater }) {
  const [rating, setRating] = useState(0)
  const [score, setScore] = useState(null)
  const [comment, setComment] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const submit = async () => {
    setBusy(true)
    setError(null)
    try {
      await appointmentApi.review(item.appointmentId, rating, comment.trim() || null)
      // Klinika haqidagi savol ixtiyoriy: javob berilmasa ham shifokorga baho saqlanadi
      if (item.askClinic && score !== null) {
        await appointmentApi.submitSurvey(item.appointmentId, score, null).catch(() => {})
      }
      onDone()
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <div className="survey-item">
      <div>
        <h2 className="h3">{t("{0} qabuli qanday o'tdi?", { 0: item.doctorName })}</h2>
        <p className="muted small">
          {[t(item.specialtyName), td(item.serviceName), formatDateTime(item.startAt), item.personName].filter(Boolean).join(' · ')}
        </p>
      </div>

      <StarPicker value={rating} onChange={setRating} legend={t('Shifokorga baho')} />

      {rating > 0 && (
        <textarea rows={2} maxLength={1000} value={comment} onChange={(e) => setComment(e.target.value)}
          placeholder={rating <= 3 ? t('Nima yoqmadi? Nimani yaxshilashimiz mumkin?') : t('Izoh (ixtiyoriy)')}
          aria-label={t('Izoh')} />
      )}

      {item.askClinic && (
        <div className="survey-clinic">
          <p className="field-label">{t("Klinikamizni do'stlaringizga tavsiya qilarmidingiz?")}</p>
          <p className="muted small">{t("0 — aslo, 10 — albatta. Bu savol faqat bir marta beriladi.")}</p>
          <div className="score-row" role="radiogroup" aria-label={t("Klinikani tavsiya qilish")}>
            {Array.from({ length: 11 }, (_, n) => (
              <button key={n} type="button" role="radio" aria-checked={score === n}
                className={`score-btn${score === n ? ' is-active' : ''}`} onClick={() => setScore(score === n ? null : n)}>{n}</button>
            ))}
          </div>
        </div>
      )}

      <Alert>{error}</Alert>
      <div className="row-actions">
        <button type="button" className="btn btn-primary btn-sm" disabled={!rating || busy} onClick={submit}>
          {busy ? t('Yuborilmoqda') : t('Yuborish')}
        </button>
        <button type="button" className="btn btn-ghost btn-sm" disabled={busy} onClick={onLater}>{t('Keyinroq')}</button>
      </div>
    </div>
  )
}
