import { useMemo, useState } from 'react'
import { appointmentApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useLive } from '../../hooks/useLive.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import RecordsTabs from '../../components/RecordsTabs.jsx'
import LabValuesTable from '../../components/LabValuesTable.jsx'
import LabResultList from '../../components/LabResultList.jsx'
import { ORDER_STATUS, parseLocal } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

const SELF = 'self'

/**
 * Tahlillar bir joyda: topshirilishi kerak bo'lganlari, natija fayllari va laboratoriya kiritgan
 * ko'rsatkichlar (normaga nisbatan, vaqt bo'yicha o'zgarishi bilan).
 */
export default function MyResultsPage() {
  const { data: values, error, loading, reload } = useLoad(() => appointmentApi.labValues(), [], 'my:labValues')
  const { data: files, error: filesError, reload: reloadFiles } = useLoad(() => appointmentApi.labResults(), [], 'my:labs')
  const { data: orders } = useLoad(() => appointmentApi.orders().catch(() => []), [])
  useLive('lab', () => { reload(); reloadFiles() })
  const [person, setPerson] = useState(SELF)

  const people = useMemo(() => {
    const map = new Map()
    ;(values ?? []).forEach((v) => v.familyMemberId && map.set(String(v.familyMemberId), v.personName))
    ;(files ?? []).forEach((f) => f.familyMemberId && map.set(String(f.familyMemberId), f.patientName))
    return [...map.entries()]
  }, [values, files])
  const mine = (x) => (person === SELF ? !x.familyMemberId : String(x.familyMemberId) === person)
  const rows = (values ?? []).filter(mine)
  const myFiles = (files ?? []).filter(mine)
  // 16.11: laboratoriya bekor qilgan buyurtma 30 kun davomida sababi bilan ko'rinadi
  const recentCancel = (o) => o.status === 'CANCELLED' && o.cancelReason && o.cancelledAt
    && Date.now() - parseLocal(o.cancelledAt).getTime() < 30 * 86400000
  const pending = (orders ?? []).filter((o) => o.kind === 'LAB' && (o.status === 'ORDERED' || o.status === 'IN_PROGRESS' || recentCancel(o)))

  return (
    <div className="container page narrow">
      <RecordsTabs />
      <div className="page-head"><h1>{t('Tahlillar')}</h1></div>
      <p className="muted measure">
        {t("Normadan chetga chiqqan ko'rsatkichlar belgilanadi. Bu tibbiy xulosa emas: natijalarni shifokor bilan birga ko'rib chiqing.")}
      </p>
      {people.length > 0 && (
        <div className="tabs" role="tablist" aria-label={t('Kimning kartasi')}>
          {[[SELF, t("O'zim")], ...people].map(([key, label]) => (
            <button key={key} type="button" role="tab" aria-selected={person === key}
              className={`tab${person === key ? ' is-active' : ''}`} onClick={() => setPerson(key)}>{label}</button>
          ))}
        </div>
      )}
      <Alert>{error?.message || filesError?.message}</Alert>

      {pending.length > 0 && (
        <section className="panel" aria-labelledby="pending-title">
          <h2 id="pending-title" className="h3">{t('Topshirilishi kerak')}</h2>
          <ul className="plain-list">
            {pending.map((o) => (
              <li key={o.id} className="plain-row">
                <span className="grow">
                  <strong>{o.title}</strong>
                  <br /><span className="muted small">{o.doctorName}{o.note && ` · ${o.note}`}</span>
                  {o.cancelReason && <><br /><span className="small order-cancel-reason">{t("Laboratoriya bekor qildi: {0}", { 0: o.cancelReason })}</span></>}
                </span>
                <span className={`badge badge-${o.status === 'CANCELLED' ? 'danger' : ORDER_STATUS[o.status].tone}`}>
                  {o.status === 'ORDERED' ? t('Topshirilmagan') : o.status === 'CANCELLED' ? t('Bekor qilingan') : t('Tayyorlanmoqda')}
                </span>
              </li>
            ))}
          </ul>
        </section>
      )}

      {loading && !values ? <Loading /> : rows.length === 0 && myFiles.length === 0 ? (
        <EmptyState title={t("Tahlil natijalari hali yo'q")}>
          {t("Laboratoriya natijani kiritganda shu yerda paydo bo'ladi va sizga xabar keladi.")}
        </EmptyState>
      ) : (
        <>
          {rows.length > 0 && (
            <section aria-labelledby="values-title">
              <h2 id="values-title" className="h3">{t("Ko'rsatkichlar")}</h2>
              <LabValuesTable values={rows} translate />
            </section>
          )}
          {myFiles.length > 0 && (
            <section className="lab-section" aria-labelledby="files-title">
              <h2 id="files-title" className="h3">{t('Natija fayllari')}</h2>
              <LabResultList results={myFiles} download={appointmentApi.labFile} />
            </section>
          )}
        </>
      )}
    </div>
  )
}
