import { Link } from 'react-router-dom'
import { t } from '../i18n/index.js'

/** Bemor ismi: bosilsa uning tibbiy kartasi ochiladi (oila a'zosi bo'lsa, o'sha kishining kartasi). */
export default function PatientLink({ patientId, memberId, children, className = 'appt-title' }) {
  if (!patientId) return <span className={className}>{children}</span>
  const to = `/patients/${patientId}${memberId ? `?member=${memberId}` : ''}`
  return <Link className={`${className} patient-link`} to={to} title={t("Tibbiy kartani ochish")}>{children}</Link>
}
