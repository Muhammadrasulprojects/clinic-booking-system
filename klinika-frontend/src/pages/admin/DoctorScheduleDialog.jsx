import { useMemo } from 'react'
import { adminScheduleApi } from '../../api/endpoints.js'
import Modal from '../../components/Modal.jsx'
import ScheduleEditor from '../../components/ScheduleEditor.jsx'
import TimeOffSection from '../doctor/TimeOffSection.jsx'
import { t } from '../../i18n/index.js'

/** Admin shifokorning haftalik jadvali va ta'tillarini boshqaradi (shifokor o'zi ko'radigan shakllar bilan bir xil). */
export default function DoctorScheduleDialog({ doctor, onClose }) {
  const api = useMemo(() => adminScheduleApi(doctor.id), [doctor.id])
  return (
    <Modal title={t("{0}: ish jadvali", { 0: doctor.fullName })} onClose={onClose}>
      <ScheduleEditor api={api} />
      <TimeOffSection api={api} forAdmin />
    </Modal>
  )
}
