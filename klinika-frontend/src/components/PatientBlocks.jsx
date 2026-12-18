import { Link } from 'react-router-dom'
import { appointmentApi } from '../api/endpoints.js'
import { useLoad } from '../hooks/useLoad.js'
import { formatLongDate } from '../utils/format.js'
import { t } from '../i18n/index.js'

/** Bemorga: shifokor tavsiya qilgan qayta qabullar (hali yozilmaganlari). */
export function FollowUpsBlock() {
  const { data } = useLoad(() => appointmentApi.followUps(), [])
  if (!data?.length) return null
  return (
    <section className="waitlist" aria-labelledby="followups-title">
      <h2 id="followups-title" className="h3">{t('Qayta qabul tavsiyalari')}</h2>
      <p className="muted small">{t('Shifokor shu sanalarda qayta ko\'rikka kelishni tavsiya qilgan.')}</p>
      <ul className="waitlist-list">
        {data.map((f) => (
          <li key={f.id}>
            <div>
              <Link to={`/doctors/${f.doctorId}`} className="appt-title">{f.doctorName}</Link>
              <span className="muted"> · {t(f.specialtyName)} · {formatLongDate(f.dueDate)}</span>
              {f.note && <div className="muted small">{f.note}</div>}
            </div>
            <Link to={`/doctors/${f.doctorId}`} className="btn btn-primary btn-sm">{t('Yozilish')}</Link>
          </li>
        ))}
      </ul>
    </section>
  )
}
