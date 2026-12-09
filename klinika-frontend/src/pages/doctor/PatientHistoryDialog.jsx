import { useState } from 'react'
import { Link } from 'react-router-dom'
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
import HealthProfile, { HealthBanner } from '../../components/HealthProfile.jsx'
import { t } from '../../i18n/index.js'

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
  const { data: health, reload: reloadHealth } = useLoad(
    () => doctorPanelApi.healthProfile(patientId, familyMemberId).catch(() => null), [patientId, familyMemberId])
  const [uploading, setUploading] = useState(false)
  const [editHealth, setEditHealth] = useState(false)
  const canUpload = appointment.status !== 'CANCELLED'

  return (
    <Modal title={t("{0}: tibbiy tarix", { 0: patientName })} onClose={onClose}>
      <div className="stack">
        <p className="small">
          <Link to={`/patients/${patientId}${familyMemberId ? `?member=${familyMemberId}` : ''}`}>{t("To'liq kartani ochish (qabullar, oila a'zolari)")}</Link>
        </p>
        {appointment.accountName && (
          <p className="muted small">{t("Akkaunt egasi: {0}", { 0: appointment.accountName })}</p>
        )}
        <Alert>{error?.message || labError?.message}</Alert>
        <HealthBanner profile={health} />

        <section>
          <div className="section-head">
            <h3 className="h3">{t("Sog'liq profili")}</h3>
            <button type="button" className="btn btn-ghost btn-sm" onClick={() => setEditHealth((v) => !v)}>
              {editHealth ? t("Yopish") : health?.filled ? t("Ko'rish / tahrirlash") : t("To'ldirish")}
            </button>
          </div>
          {!editHealth && health?.filled && (
            <p className="muted small">
              {[health.bloodGroup && t("Qon: {0}{1}", { 0: health.bloodGroup, 1: health.rh === 'POSITIVE' ? '+' : health.rh === 'NEGATIVE' ? '−' : '' }),
                health.heightCm && `${health.heightCm} sm`, health.weightKg && t("{0} kg", { 0: health.weightKg }),
                health.currentMedications && t("Dorilar: {0}", { 0: health.currentMedications })].filter(Boolean).join(' · ') || t("Ma'lumot kam")}
            </p>
          )}
          {editHealth && (
            <HealthProfile compact deps={[patientId, familyMemberId]} onSaved={reloadHealth}
              api={{ get: () => doctorPanelApi.healthProfile(patientId, familyMemberId),
                     save: (d) => doctorPanelApi.saveHealthProfile(patientId, familyMemberId, d) }} />
          )}
        </section>

        <section>
          <div className="section-head">
            <h3 className="h3">{t("Tahlil natijalari")}</h3>
            {canUpload && (
              <button type="button" className="btn btn-ghost btn-sm" onClick={() => setUploading((u) => !u)}>
                {uploading ? t("Yopish") : t("Tahlil yuklash")}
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
            <p className="muted">{t("Tahlil natijalari yuklanmagan.")}</p>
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
            <h3 className="h3">{t("Ko'rsatkichlar dinamikasi")}</h3>
            <LabValuesTable values={values} />
          </section>
        )}

        <section>
          <h3 className="h3">{t("Xulosa va retseptlar")}</h3>
          {loading ? (
            <Loading />
          ) : data?.length === 0 ? (
            <p className="muted">{t("Bu bemor bo'yicha tibbiy yozuvlar hali yo'q.")}</p>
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
