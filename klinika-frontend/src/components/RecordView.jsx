import { formatDateTime, formatLongDate, formatTime } from '../utils/format.js'
import { t, td } from '../i18n/index.js'
import { drugDetails } from '../utils/rx.js'

/**
 * Bitta tibbiy yozuvni o'qish uchun ko'rsatadi: bemor kabinetida va shifokor ko'radigan tarixda.
 * showPerson: yozuv kimga tegishli ekanini ko'rsatish (bemor kabinetida oila a'zolari aralash bo'lganda).
 * bare: sana va shifokor yuqorida allaqachon ko'rsatilgan bo'lsa (yig'iladigan ro'yxatda), takrorlanmaydi.
 */
export default function RecordView({ record, actions, showPerson = false, bare = false }) {
  return (
    <article className="record" id={`visit-${record.appointmentId}`}>
      {bare ? (actions && <header className="record-head is-bare">{actions}</header>) : (
      <header className="record-head">
        <div>
          <h2 className="record-date">
            {formatLongDate(record.visitAt)}, {formatTime(record.visitAt)}
          </h2>
          <p className="muted">
            {showPerson && <strong className="record-person">{record.patientName}. </strong>}
            {record.doctorName}, {t(record.specialtyName)}
            {record.serviceName && `, ${td(record.serviceName)}`}
          </p>
        </div>
        {actions}
      </header>
      )}

      <dl className="record-body">
        {record.complaints && (
          <div>
            <dt>{t('Shikoyatlar')}</dt>
            <dd>{record.complaints}</dd>
          </div>
        )}
        {record.diagnosis && (
          <div>
            <dt>{t('Tashxis')}</dt>
            <dd>
              {record.diagnosis}
              {record.icd10Code && <span className="icd-code" title={t('XKT-10 kodi')}>{record.icd10Code}</span>}
            </dd>
          </div>
        )}
        {record.recommendations && (
          <div>
            <dt>{t('Tavsiyalar')}</dt>
            <dd>{record.recommendations}</dd>
          </div>
        )}
      </dl>

      {record.items.length > 0 && (
        <div className="rx-list">
          <p className="rx-list-title">{t('Dorilar')}</p>
          <ul>
            {record.items.map((item, i) => (
              <li key={i}>
                <strong>{item.drugName}</strong>
                {drugDetails(item) && <span className="muted">{drugDetails(item)}</span>}
              </li>
            ))}
          </ul>
        </div>
      )}

      {record.amendments?.length > 0 && (
        <ul className="amendments">
          {record.amendments.map((a, i) => (
            <li key={i}>
              <strong>{t('Tuzatish kiritilgan')}</strong> {formatDateTime(a.createdAt)}, {a.editedByName}: {a.reason}
            </li>
          ))}
        </ul>
      )}
    </article>
  )
}
