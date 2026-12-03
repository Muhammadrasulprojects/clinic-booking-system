import { useEffect, useMemo, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { appointmentApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import RecordView from '../../components/RecordView.jsx'
import RecordsTabs from '../../components/RecordsTabs.jsx'
import { formatLongDate } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

const ALL = 'all'
const SELF = 'self'

/**
 * Tashriflar: har bir qabul bitta qisqa qator (sana, shifokor, tashxis). Bosilganda shifokorning
 * to'liq xulosasi ochiladi. Oila a'zolari bo'lsa, kim bo'yicha ko'rishni tanlash mumkin.
 */
export default function MyRecordsPage() {
  const { data, error, loading } = useLoad(() => appointmentApi.records(), [], 'my:records')
  const { hash } = useLocation()
  const [downloadError, setDownloadError] = useState(null)
  const [person, setPerson] = useState(ALL)
  const target = hash.startsWith('#visit-') ? hash.slice(1) : null

  // "Mening qabullarim"dan kelganda kerakli tashrif ochiq turadi va ko'rinadi
  useEffect(() => {
    if (data && target) document.getElementById(target)?.scrollIntoView({ block: 'start' })
  }, [data, target])

  const people = useMemo(() => {
    const map = new Map()
    ;(data ?? []).forEach((x) => x.familyMemberId && map.set(String(x.familyMemberId), x.patientName))
    return [...map.entries()]
  }, [data])
  const records = (data ?? []).filter((x) => person === ALL || (person === SELF ? !x.familyMemberId : String(x.familyMemberId) === person))

  const download = (record) => appointmentApi.recordPdf(record.appointmentId).catch((err) => setDownloadError(err.message))

  return (
    <div className="container page narrow">
      <RecordsTabs />
      <div className="page-head"><h1>{t('Tashriflar')}</h1></div>
      <p className="muted measure">{t("Har bir qabuldan keyin shifokor yozgan xulosa. Ochish uchun tashrifni bosing.")}</p>

      {people.length > 0 && (
        <div className="tabs" role="tablist" aria-label={t('Kimning kartasi')}>
          {[[ALL, t('Hammasi')], [SELF, t("O'zim")], ...people].map(([key, label]) => (
            <button key={key} type="button" role="tab" aria-selected={person === key}
              className={`tab${person === key ? ' is-active' : ''}`} onClick={() => setPerson(key)}>
              {label}
            </button>
          ))}
        </div>
      )}

      <Alert>{error?.message}</Alert>
      <Alert onClose={() => setDownloadError(null)}>{downloadError}</Alert>

      {loading && !data ? (
        <Loading />
      ) : records.length === 0 ? (
        <EmptyState title={t("Tashriflar hali yo'q")}>
          {t("Qabuldan keyin shifokor xulosasi shu yerda paydo bo'ladi.")}{' '}
          <Link to="/doctors">{t('Qabulga yozilish')}</Link>
        </EmptyState>
      ) : (
        <ul className="visit-list">
          {records.map((record, i) => (
            <li key={record.id}>
              <details className="visit" open={target ? target === `visit-${record.appointmentId}` : i === 0}>
                <summary>
                  <span className="visit-date">{formatLongDate(record.visitAt)}</span>
                  <span className="visit-who">
                    {people.length > 0 && <strong>{record.patientName} · </strong>}
                    {record.doctorName}, {t(record.specialtyName)}
                  </span>
                  <span className="visit-diag">{record.diagnosis || t("Tashxis yozilmagan")}</span>
                </summary>
                <RecordView record={record} bare
                  actions={<button type="button" className="btn btn-ghost btn-sm" onClick={() => download(record)}>{t('PDF yuklab olish')}</button>} />
              </details>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
