import { doctorPanelApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Modal from '../../components/Modal.jsx'
import Alert from '../../components/Alert.jsx'
import Loading from '../../components/Loading.jsx'
import { formatDateTime } from '../../utils/format.js'

/** Bemorning klinikadagi barcha o'tkazilgan qabullari va shifokorlar izohlari. */
export default function PatientHistoryDialog({ patientId, patientName, onClose }) {
  const { data, error, loading } = useLoad(() => doctorPanelApi.patientHistory(patientId), [patientId])

  return (
    <Modal title={`${patientName}: qabullar tarixi`} onClose={onClose}>
      <Alert>{error?.message}</Alert>
      {loading ? (
        <Loading />
      ) : data?.length === 0 ? (
        <p className="muted">Bu bemorning o'tkazilgan qabullari hali yo'q.</p>
      ) : (
        <ol className="history">
          {data?.map((a) => (
            <li key={a.id}>
              <p className="history-head">
                <strong>{formatDateTime(a.startAt)}</strong>
                <span className="muted">
                  {a.doctorName}, {a.specialtyName}
                </span>
              </p>
              {a.doctorNote ? <p className="history-note">{a.doctorNote}</p> : <p className="muted small">Izoh yozilmagan</p>}
            </li>
          ))}
        </ol>
      )}
    </Modal>
  )
}
