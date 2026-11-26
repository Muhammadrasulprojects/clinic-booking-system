import { formatDateTime, formatLongDate, formatTime } from '../utils/format.js'
import { t } from '../i18n/index.js'

/**
 * Bitta tibbiy yozuvni o'qish uchun ko'rsatadi: bemor kabinetida va shifokor ko'radigan tarixda.
 * showPerson: yozuv kimga tegishli ekanini ko'rsatish (bemor kabinetida oila a'zolari aralash bo'lganda).
 */
export default function RecordView({ record, actions, showPerson = false }) {
  return (
    <article className="record" id={`visit-${record.appointmentId}`}>
      <header className="record-head">
        <div>
          <h2 className="record-date">
            {formatLongDate(record.visitAt)}, {formatTime(record.visitAt)}
          </h2>
          <p className="muted">
            {showPerson && <strong className="record-person">{record.patientName}. </strong>}
            {record.doctorName}, {t(record.specialtyName)}
            {record.serviceName && `, ${record.serviceName}`}
          </p>
        </div>
        {actions}
      </header>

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
        <div className="table-wrap rx-table">
          <table className="table">
            <thead>
              <tr>
                <th>{t('Dori')}</th>
                <th>{t('Doza')}</th>
                <th>{t('Qabul qilish tartibi')}</th>
                <th>{t('Muddat')}</th>
              </tr>
            </thead>
            <tbody>
              {record.items.map((item, i) => (
                <tr key={i}>
                  <td>
                    <strong>{item.drugName}</strong>
                    {item.note && <div className="muted small">{item.note}</div>}
                  </td>
                  <td>{item.dosage ?? '—'}</td>
                  <td>{item.frequency ?? '—'}</td>
                  <td>{item.duration ?? '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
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
