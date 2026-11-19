import { t } from '../../i18n/index.js'
import { useState } from 'react'
import { appointmentApi, doctorApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Modal from '../../components/Modal.jsx'
import Alert from '../../components/Alert.jsx'
import Loading from '../../components/Loading.jsx'
import SlotPicker from '../../components/SlotPicker.jsx'
import { formatDateTime } from '../../utils/format.js'

/** Qabulni shu shifokorda boshqa bo'sh vaqtga ko'chirish. */
export default function RescheduleDialog({ appointment, onClose, onDone }) {
  const { data: doctor, error: loadError, loading } = useLoad(() => doctorApi.get(appointment.doctorId), [appointment.doctorId])
  const [chosen, setChosen] = useState(null)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const [refresh, setRefresh] = useState(0)

  const submit = async () => {
    setBusy(true)
    setError(null)
    try {
      const updated = await appointmentApi.reschedule(appointment.id, chosen.startAt)
      onDone(updated)
    } catch (err) {
      setError(err.message)
      setBusy(false)
      if (err.status === 409) {
        setChosen(null)
        setRefresh((r) => r + 1)
      }
    }
  }

  return (
    <Modal
      title={t("Qabulni ko'chirish")}
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose} disabled={busy}>
            {t('Ortga')}
          </button>
          <button type="button" className="btn btn-primary" onClick={submit} disabled={!chosen || busy}>
            {busy ? t("Ko'chirilmoqda") : chosen ? t("{when} ga ko'chirish", { when: formatDateTime(chosen.startAt) }) : t('Yangi vaqtni tanlang')}
          </button>
        </>
      }
    >
      <div className="stack">
        <p className="muted">
          {t('{doctor} bilan hozirgi vaqt:', { doctor: appointment.doctorName })}{' '}
          <strong>{formatDateTime(appointment.startAt)}</strong>. {t('Yangi vaqtni shifokor qayta tasdiqlaydi.')}
        </p>
        <Alert>{loadError?.message || error}</Alert>
        {loading ? <Loading /> : doctor && (
          <SlotPicker doctor={doctor} serviceId={appointment.serviceId} selected={chosen} onSelect={setChosen}
            refreshKey={refresh} />
        )}
      </div>
    </Modal>
  )
}
