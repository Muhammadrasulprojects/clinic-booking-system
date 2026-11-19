import { useState } from 'react'
import { doctorPanelApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useAuth } from '../../auth/AuthContext.jsx'
import Modal from '../../components/Modal.jsx'
import Alert from '../../components/Alert.jsx'
import Loading from '../../components/Loading.jsx'
import RecordView from '../../components/RecordView.jsx'
import LabResultList from '../../components/LabResultList.jsx'
import LabUploadForm from '../../components/LabUploadForm.jsx'
import LabValuesTable from '../../components/LabValuesTable.jsx'

/**
 * Bemorning klinikadagi tibbiy tarixi: tahlil natijalari va barcha shifokorlar yozgan xulosa, retseptlar.
 * appointment: shifokorning shu bemor bilan qabuli. Oila a'zosi bo'lsa, faqat o'sha kishining tarixi ko'rsatiladi,
 * yuklangan tahlil ham shu qabulga biriktiriladi.
 */
export default function PatientHistoryDialog({ appointment, onClose }) {
  const { user } = useAuth()
  const { patientId, familyMemberId, patientName } = appointment
  const { data, error, loading } = useLoad(() => doctorPanelApi.patientRecords(patientId, familyMemberId), [patientId, familyMemberId])
  const { data: labs, error: labError, reload: reloadLabs } = useLoad(
    () => doctorPanelApi.labResults(patientId, familyMemberId), [patientId, familyMemberId])
  const { data: values } = useLoad(() => doctorPanelApi.labValues(patientId, familyMemberId), [patientId, familyMemberId])
  const [uploading, setUploading] = useState(false)
  const canUpload = appointment.status !== 'CANCELLED'

  return (
    <Modal title={`${patientName}: tibbiy tarix`} onClose={onClose}>
      <div className="stack">
        {appointment.accountName && (
          <p className="muted small">Akkaunt egasi: {appointment.accountName}</p>
        )}
        <Alert>{error?.message || labError?.message}</Alert>

        <section>
          <div className="section-head">
            <h3 className="h3">Tahlil natijalari</h3>
            {canUpload && (
              <button type="button" className="btn btn-ghost btn-sm" onClick={() => setUploading((u) => !u)}>
                {uploading ? 'Yopish' : 'Tahlil yuklash'}
              </button>
            )}
          </div>
          {uploading && (
            <LabUploadForm
              upload={(title, file) => doctorPanelApi.uploadLab(appointment.id, title, file)}
              onDone={() => {
                setUploading(false)
                reloadLabs()
              }}
            />
          )}
          {labs?.length === 0 ? (
            <p className="muted">Tahlil natijalari yuklanmagan.</p>
          ) : labs && (
            <LabResultList
              results={labs}
              download={doctorPanelApi.labFile}
              canRemove={(r) => r.uploadedBy === user.id}
              onRemove={async (r) => {
                await doctorPanelApi.removeLab(r.id)
                reloadLabs()
              }}
            />
          )}
        </section>

        {values?.length > 0 && (
          <section>
            <h3 className="h3">Ko'rsatkichlar dinamikasi</h3>
            <LabValuesTable values={values} />
          </section>
        )}

        <section>
          <h3 className="h3">Xulosa va retseptlar</h3>
          {loading ? (
            <Loading />
          ) : data?.length === 0 ? (
            <p className="muted">Bu bemor bo'yicha tibbiy yozuvlar hali yo'q.</p>
          ) : (
            <div className="record-list is-compact">
              {data?.map((record) => (
                <RecordView key={record.id} record={record} />
              ))}
            </div>
          )}
        </section>
      </div>
    </Modal>
  )
}
