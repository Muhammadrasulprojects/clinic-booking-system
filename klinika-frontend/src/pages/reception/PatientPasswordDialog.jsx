import { useState } from 'react'
import { receptionApi } from '../../api/endpoints.js'
import Modal from '../../components/Modal.jsx'
import Alert from '../../components/Alert.jsx'
import TempPasswordDialog from '../../components/TempPasswordDialog.jsx'
import { PatientPicker } from './NewAppointmentDialog.jsx'
import { t } from '../../i18n/index.js'

/**
 * Bemor saytdagi parolini unutdi (klinikaga keldi yoki qo'ng'iroq qildi). Registrator: bemorni topadi →
 * shaxsini tekshiradi → vaqtinchalik parol beradi. Bemor u bilan kirib, o'zi yangi parol qo'yadi.
 */
export default function PatientPasswordDialog({ initialPatient = null, onClose }) {
  const [patient, setPatient] = useState(initialPatient)
  const [issued, setIssued] = useState(null)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  if (issued) return <TempPasswordDialog issued={issued} onClose={onClose} />

  const issue = async () => {
    setBusy(true)
    setError(null)
    try {
      const res = await receptionApi.patientTempPassword(patient.id)
      setIssued({ user: patient, password: res.password, email: res.email })
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal title={t("Bemor parolini tiklash")} onClose={onClose}
      footer={patient && (
        <button type="button" className="btn btn-primary" disabled={busy} onClick={issue}>
          {busy ? t("Yaratilmoqda") : t("Vaqtinchalik parol berish")}
        </button>
      )}>
      <div className="stack">
        <Alert>{error}</Alert>
        {patient ? (
          <>
            <p><strong>{patient.fullName}</strong>{patient.phone && <span className="muted">, {patient.phone}</span>}</p>
            <p className="muted small">{patient.email}</p>
            <Alert tone="info">
              {t("Avval bu haqiqatan o'sha odam ekaniga ishonch hosil qiling (pasport yoki telefon raqami). Eski parol darhol ishlamay qoladi; bemor vaqtinchalik parol bilan kirib, o'zi yangi parol qo'yadi.")}
            </Alert>
            <div><button type="button" className="btn btn-ghost btn-sm" onClick={() => setPatient(null)}>{t("Boshqa bemorni tanlash")}</button></div>
          </>
        ) : (
          <>
            <p className="muted small">{t("Bemorni ism, telefon yoki email bo'yicha toping.")}</p>
            <PatientPicker onPick={setPatient} />
          </>
        )}
      </div>
    </Modal>
  )
}
