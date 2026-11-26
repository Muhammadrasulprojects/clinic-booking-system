import { t } from '../../i18n/index.js'
import { useState } from 'react'
import { appointmentApi } from '../../api/endpoints.js'
import Modal from '../../components/Modal.jsx'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import { formatDateTime } from '../../utils/format.js'

const LABELS = { 1: t("Juda yomon"), 2: t("Yomon"), 3: t("O'rtacha"), 4: t("Yaxshi"), 5: t("A'lo") }

export default function ReviewDialog({ appointment, onClose, onDone }) {
  const [rating, setRating] = useState(0)
  const [hover, setHover] = useState(0)
  const [comment, setComment] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const shown = hover || rating

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await appointmentApi.review(appointment.id, rating, comment || null)
      onDone(rating)
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal
      title={t('Shifokorga baho bering')}
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose} disabled={busy}>
            {t('Ortga')}
          </button>
          <button type="submit" form="review-form" className="btn btn-primary" disabled={!rating || busy}>
            {busy ? t('Yuborilmoqda') : t('Bahoni yuborish')}
          </button>
        </>
      }
    >
      <form id="review-form" className="stack" onSubmit={submit}>
        <p className="muted">
          {appointment.doctorName}, {formatDateTime(appointment.startAt)}.{' '}
          {t("Bahoingiz boshqa bemorlarga shifokor tanlashda yordam beradi. Ismingiz qisqartirilgan holda ko'rsatiladi.")}
        </p>
        <Alert>{error}</Alert>

        <fieldset className="star-picker" onMouseLeave={() => setHover(0)}>
          <legend>{t('Baho')}</legend>
          <div className="star-picker-row">
            {[1, 2, 3, 4, 5].map((i) => (
              <label key={i} className={i <= shown ? 'is-on' : ''} onMouseEnter={() => setHover(i)}>
                <input type="radio" name="rating" value={i} checked={rating === i} onChange={() => setRating(i)}
                  className="visually-hidden" />
                <span aria-hidden="true">★</span>
                <span className="visually-hidden">{i} — {t(LABELS[i])}</span>
              </label>
            ))}
            <span className="star-picker-label">{shown ? t(LABELS[shown]) : t('Yulduzchani tanlang')}</span>
          </div>
        </fieldset>

        <Field label={t('Izoh (ixtiyoriy)')} name="comment" as="textarea" maxLength={1000} value={comment}
          onChange={(e) => setComment(e.target.value)} placeholder={t("Qabul qanday o'tdi?")} />
      </form>
    </Modal>
  )
}
