import { useEffect, useMemo, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { appointmentApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import RecordView from '../../components/RecordView.jsx'
import RecordsTabs from '../../components/RecordsTabs.jsx'
import LabResultList from '../../components/LabResultList.jsx'
import { InvoicesBlock, OrdersBlock } from '../../components/PatientBlocks.jsx'
import { plural, t } from '../../i18n/index.js'

const ALL = 'all'
const SELF = 'self'

/** Bemorning tibbiy kartasi: o'zi va oila a'zolari bo'yicha xulosalar, retseptlar va tahlil natijalari. */
export default function MyRecordsPage() {
  const { data, error, loading } = useLoad(() => appointmentApi.records(), [], 'my:records')
  const { data: labs, error: labError } = useLoad(() => appointmentApi.labResults(), [], 'my:labs')
  const { hash } = useLocation()
  const [downloading, setDownloading] = useState(null)
  const [downloadError, setDownloadError] = useState(null)
  const [person, setPerson] = useState(ALL)

  // "Mening qabullarim"dan kelganda kerakli tashrifga o'tkazamiz
  useEffect(() => {
    if (data && hash) document.getElementById(hash.slice(1))?.scrollIntoView({ block: 'start' })
  }, [data, hash])

  // Filtr: yozuvlarda uchragan kishilar. Oila a'zolari bo'lmasa, filtr ko'rsatilmaydi.
  const people = useMemo(() => {
    const map = new Map()
    ;[...(data ?? []), ...(labs ?? [])].forEach((x) => {
      if (x.familyMemberId) map.set(String(x.familyMemberId), x.patientName)
    })
    return [...map.entries()]
  }, [data, labs])

  const matches = (x) => person === ALL || (person === SELF ? !x.familyMemberId : String(x.familyMemberId) === person)
  const records = (data ?? []).filter(matches)
  const results = (labs ?? []).filter(matches)

  const download = async (record) => {
    setDownloading(record.appointmentId)
    setDownloadError(null)
    try {
      await appointmentApi.recordPdf(record.appointmentId)
    } catch (err) {
      setDownloadError(err.message)
    } finally {
      setDownloading(null)
    }
  }

  return (
    <div className="container page narrow">
      <RecordsTabs />
      <div className="page-head">
        <h1>{t('Tibbiy karta')}</h1>
        {data?.length > 0 && <p className="muted">{plural(records.length, 'ta tashrif', ['визит', 'визита', 'визитов'], ['visit', 'visits'])}</p>}
      </div>
      <p className="muted measure">
        {t("Shifokorlar qabuldan keyin yozgan xulosa va retseptlar. Bu ma'lumotni faqat siz va sizni qabul qilgan shifokorlar ko'radi.")}
      </p>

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

      <Alert>{error?.message || labError?.message}</Alert>
      <Alert onClose={() => setDownloadError(null)}>{downloadError}</Alert>

      {results.length > 0 && (
        <section className="lab-section" aria-labelledby="lab-title">
          <h2 id="lab-title" className="h3">{t('Tahlil natijalari')}</h2>
          <LabResultList results={results} download={appointmentApi.labFile} showPerson={person === ALL && people.length > 0} />
        </section>
      )}

      <OrdersBlock />
      <InvoicesBlock />

      {loading ? (
        <Loading />
      ) : records.length === 0 ? (
        <EmptyState title={t("Tibbiy yozuvlar hali yo'q")}>
          {t("Qabuldan keyin shifokor xulosasi shu yerda paydo bo'ladi.")}{' '}
          <Link to="/doctors">{t('Qabulga yozilish')}</Link>
        </EmptyState>
      ) : (
        <div className="record-list">
          {results.length > 0 && <h2 className="h3">{t('Xulosa va retseptlar')}</h2>}
          {records.map((record) => (
            <RecordView
              key={record.id}
              record={record}
              showPerson={people.length > 0}
              actions={
                <button type="button" className="btn btn-ghost btn-sm" disabled={downloading === record.appointmentId}
                  onClick={() => download(record)}>
                  {downloading === record.appointmentId ? t('Tayyorlanmoqda') : t('PDF yuklab olish')}
                </button>
              }
            />
          ))}
        </div>
      )}
    </div>
  )
}
