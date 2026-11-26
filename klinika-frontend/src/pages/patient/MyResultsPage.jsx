import { useMemo, useState } from 'react'
import { appointmentApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useLive } from '../../hooks/useLive.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import RecordsTabs from '../../components/RecordsTabs.jsx'
import LabValuesTable from '../../components/LabValuesTable.jsx'
import { t } from '../../i18n/index.js'

const SELF = 'self'

/** Tahlil natijalari jadval ko'rinishida: ko'rsatkich, norma va vaqt bo'yicha o'zgarishi (dinamika). */
export default function MyResultsPage() {
  const { data, error, loading, reload } = useLoad(() => appointmentApi.labValues(), [], 'my:labValues')
  useLive('lab', reload)
  const [person, setPerson] = useState(SELF)

  const people = useMemo(() => {
    const map = new Map()
    ;(data ?? []).forEach((v) => v.familyMemberId && map.set(String(v.familyMemberId), v.personName))
    return [...map.entries()]
  }, [data])
  const rows = (data ?? []).filter((v) => (person === SELF ? !v.familyMemberId : String(v.familyMemberId) === person))

  return (
    <div className="container page narrow">
      <RecordsTabs />
      <div className="page-head"><h1>{t('Natijalar jadvali')}</h1></div>
      <p className="muted measure">
        {t("Laboratoriya kiritgan ko'rsatkichlar normaga nisbatan belgilanadi. Bu tibbiy xulosa emas: natijalarni shifokor bilan birga ko'rib chiqing.")}
      </p>
      {people.length > 0 && (
        <div className="tabs" role="tablist" aria-label={t('Kimning kartasi')}>
          {[[SELF, t("O'zim")], ...people].map(([key, label]) => (
            <button key={key} type="button" role="tab" aria-selected={person === key}
              className={`tab${person === key ? ' is-active' : ''}`} onClick={() => setPerson(key)}>{label}</button>
          ))}
        </div>
      )}
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : rows.length === 0 ? (
        <EmptyState title={t("Jadval ko'rinishidagi natijalar yo'q")}>
          {t("Laboratoriya natijalarni kiritganda, ular shu yerda paydo bo'ladi. Fayl ko'rinishidagi natijalar \"Xulosalar\" bo'limida.")}
        </EmptyState>
      ) : <LabValuesTable values={rows} translate />}
    </div>
  )
}
