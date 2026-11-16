import { useState } from 'react'
import { appointmentApi } from '../../api/endpoints.js'
import Modal from '../../components/Modal.jsx'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import { formatDateTime } from '../../utils/format.js'

const LABELS = { 1: 'Juda yomon', 2: 'Yomon', 3: "O'rtacha", 4: 'Yaxshi', 5: "A'lo" }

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
      title="Shifokorga baho bering"
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose} disabled={busy}>
            Ortga
          </button>
          <button type="submit" form="review-form" className="btn btn-primary" disabled={!rating || busy}>
            {busy ? 'Yuborilmoqda' : 'Bahoni yuborish'}
          </button>
        </>
      }
    >
      <form id="review-form" className="stack" onSubmit={submit}>
        <p className="muted">
          {appointment.doctorName}, {formatDateTime(appointment.startAt)}. Bahoingiz boshqa bemorlarga shifokor tanlashda
          yordam beradi. Ismingiz qisqartirilgan holda ko'rsatiladi.
        </p>
        <Alert>{error}</Alert>

        <fieldset className="star-picker" onMouseLeave={() => setHover(0)}>
          <legend>Baho</legend>
          <div className="star-picker-row">
            {[1, 2, 3, 4, 5].map((i) => (
              <label key={i} className={i <= shown ? 'is-on' : ''} onMouseEnter={() => setHover(i)}>
                <input type="radio" name="rating" value={i} checked={rating === i} onChange={() => setRating(i)}
                  className="visually-hidden" />
                <span aria-hidden="true">★</span>
                <span className="visually-hidden">{i} — {LABELS[i]}</span>
              </label>
            ))}
            <span className="star-picker-label">{shown ? LABELS[shown] : 'Yulduzchani tanlang'}</span>
          </div>
        </fieldset>

        <Field label="Izoh (ixtiyoriy)" name="comment" as="textarea" maxLength={1000} value={comment}
          onChange={(e) => setComment(e.target.value)} placeholder="Qabul qanday o'tdi?" />
      </form>
    </Modal>
  )
}
