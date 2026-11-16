import { useState } from 'react'
import { doctorPanelApi } from '../../api/endpoints.js'
import Modal from '../../components/Modal.jsx'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import { formatDateTime } from '../../utils/format.js'

/** O'tkazilgan qabul bo'yicha izoh yoki tashxis. Bemor uni "O'tgan qabullar"da ko'radi. */
export default function NoteDialog({ appointment, onClose, onSaved }) {
  const [note, setNote] = useState(appointment.doctorNote ?? '')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const save = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      onSaved(await doctorPanelApi.saveNote(appointment.id, note))
    } catch (err) {
      setError(err.fieldErrors?.note || err.message)
      setBusy(false)
    }
  }

  return (
    <Modal
      title="Qabul bo'yicha izoh"
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose} disabled={busy}>
            Ortga
          </button>
          <button type="submit" form="note-form" className="btn btn-primary" disabled={busy}>
            {busy ? 'Saqlanmoqda' : 'Saqlash'}
          </button>
        </>
      }
    >
      <form id="note-form" className="stack" onSubmit={save}>
        <p className="muted">
          {appointment.patientName}, {formatDateTime(appointment.startAt)}. Izoh bemorning qabullar tarixida ko'rinadi.
        </p>
        <Alert>{error}</Alert>
        <Field
          label="Tashxis, tavsiyalar, keyingi qadamlar"
          name="note"
          as="textarea"
          rows={6}
          maxLength={2000}
          value={note}
          onChange={(e) => setNote(e.target.value)}
          hint={`${note.length} / 2000`}
        />
      </form>
    </Modal>
  )
}
