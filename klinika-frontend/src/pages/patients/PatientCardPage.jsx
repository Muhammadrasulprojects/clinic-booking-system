import { useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { doctorApi, receptionApi, staffApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { can, useAuth } from '../../auth/AuthContext.jsx'
import Alert from '../../components/Alert.jsx'
import Loading from '../../components/Loading.jsx'
import RecordView from '../../components/RecordView.jsx'
import LabResultList from '../../components/LabResultList.jsx'
import LabValuesTable from '../../components/LabValuesTable.jsx'
import StatusBadge from '../../components/StatusBadge.jsx'
import FamilyMemberDialog from '../../components/FamilyMemberDialog.jsx'
import { HealthBanner } from '../../components/HealthProfile.jsx'
import NewAppointmentDialog from '../reception/NewAppointmentDialog.jsx'
import PatientPasswordDialog from '../reception/PatientPasswordDialog.jsx'
import { formatAge, formatDate, formatDateTime, relationLabel } from '../../utils/format.js'
import { t, td } from '../../i18n/index.js'

const LOCAL_EMAIL = '@baxamed.local'
const EMPTY_MEMBER = { fullName: '', birthDate: '', relation: 'CHILD' }

/**
 * Bemorning tibbiy kartasi (barcha xodimlar uchun, faqat ko'rish). Tepada akkaunt egasi va oila a'zolari:
 * har birining kartasi alohida. Registrator shu yerdan oila a'zosini qo'shadi va qabulga yozadi.
 */
export default function PatientCardPage() {
  const { id } = useParams()
  const { user } = useAuth()
  const [params, setParams] = useSearchParams()
  const memberId = params.get('member') ? Number(params.get('member')) : null
  const canManage = (user.role === 'RECEPTIONIST' || user.role === 'ADMIN') && can(user, 'APPOINTMENTS')

  const { data: card, error, loading, reload } = useLoad(() => staffApi.card(id, memberId), [id, memberId])
  const { data: doctors } = useLoad(() => (canManage ? doctorApi.list({ size: 100 }) : Promise.resolve(null)), [canManage])
  const [editing, setEditing] = useState(null)
  const [booking, setBooking] = useState(false)
  const [resetting, setResetting] = useState(false)
  const [notice, setNotice] = useState(null)

  const pick = (mid) => setParams(mid ? { member: String(mid) } : {}, { replace: true })
  const patient = card?.patient
  const member = card?.family.find((m) => m.id === memberId)

  return (
    <div className="container page">
      <p className="muted small"><Link to="/patients">← {t("Bemorlar")}</Link></p>
      <Alert>{error?.message}</Alert>
      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>

      {loading && !card ? <Loading /> : card && (
        <div className={`stack${loading ? ' is-refreshing' : ''}`}>
          <div className="page-head">
            <div>
              <h1>{member ? member.fullName : patient.fullName}</h1>
              <p className="muted">
                {member
                  ? t("{0}, {1}. Akkaunt egasi: {2}", { 0: relationLabel(member.relation), 1: formatAge(member.birthDate), 2: patient.fullName })
                  : [patient.phone, patient.email?.endsWith(LOCAL_EMAIL) ? null : patient.email].filter(Boolean).join(' · ')}
              </p>
            </div>
            {canManage && (
              <div className="row-actions">
                {!patient.email?.endsWith(LOCAL_EMAIL) && (
                  <button type="button" className="btn btn-ghost" onClick={() => setResetting(true)}>{t("Parolni tiklash")}</button>
                )}
                <button type="button" className="btn btn-primary" onClick={() => setBooking(true)}>{t("Qabulga yozish")}</button>
              </div>
            )}
          </div>

          <section className="panel stack">
            <div className="section-head">
              <h2 className="h3">{t("Oila a'zolari")}</h2>
              {canManage && (
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => setEditing(EMPTY_MEMBER)}>
                  {t("+ Oila a'zosi")}
                </button>
              )}
            </div>
            <div className="tabs" role="tablist">
              <button type="button" role="tab" aria-selected={!memberId} className={`tab${!memberId ? ' is-active' : ''}`}
                onClick={() => pick(null)}>
                {patient.fullName}
              </button>
              {card.family.map((m) => (
                <button key={m.id} type="button" role="tab" aria-selected={memberId === m.id}
                  className={`tab${memberId === m.id ? ' is-active' : ''}`} onClick={() => pick(m.id)}>
                  {m.fullName} <span className="muted small">({relationLabel(m.relation)})</span>
                </button>
              ))}
            </div>
            {card.family.length === 0 && (
              <p className="muted small">{t("Oila a'zolari qo'shilmagan. Bola yoki ota-ona bilan kelsa, ularni shu akkauntga qo'shing: har birining kartasi alohida yuritiladi.")}</p>
            )}
            {member && canManage && (
              <div>
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => setEditing(member)}>
                  {t("Ma'lumotini tahrirlash")}
                </button>
              </div>
            )}
          </section>

          <HealthBanner profile={card.health} />

          <section className="panel stack">
            <h2 className="h3">{t("Sog'liq profili")}</h2>
            <HealthSummary health={card.health} />
          </section>

          <section className="panel stack">
            <h2 className="h3">{t("Qabullar")}</h2>
            {card.appointments.length === 0 ? (
              <p className="muted">{t("Qabullar yo'q.")}</p>
            ) : (
              <div className="table-wrap">
                <table className="table">
                  <thead>
                    <tr>
                      <th>{t("Vaqti")}</th>
                      <th>{t("Shifokor")}</th>
                      <th>{t("Xizmat")}</th>
                      <th>{t("Holati")}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {card.appointments.map((a) => (
                      <tr key={a.id}>
                        <td className="nowrap">{formatDateTime(a.startAt)}</td>
                        <td>{a.doctorName}<div className="muted small">{t(a.specialtyName)}</div></td>
                        <td>{a.serviceName ? td(a.serviceName) : '—'}</td>
                        <td><StatusBadge status={a.status} /></td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          <section className="panel stack">
            <h2 className="h3">{t("Xulosa va retseptlar")}</h2>
            {card.records.length === 0 ? (
              <p className="muted">{t("Bu bemor bo'yicha tibbiy yozuvlar hali yo'q.")}</p>
            ) : (
              <div className="record-list is-compact">
                {card.records.map((r) => <RecordView key={r.id} record={r} />)}
              </div>
            )}
          </section>

          <section className="panel stack">
            <h2 className="h3">{t("Tahlil natijalari")}</h2>
            {card.labResults.length === 0 ? (
              <p className="muted">{t("Tahlil natijalari yuklanmagan.")}</p>
            ) : (
              <LabResultList results={card.labResults} download={staffApi.labFile} />
            )}
            {card.labValues.length > 0 && (
              <>
                <h3 className="h4">{t("Ko'rsatkichlar dinamikasi")}</h3>
                <LabValuesTable values={card.labValues} />
              </>
            )}
          </section>

          <p className="muted small">{t("Kartani ochganingiz audit jurnaliga yozildi.")}</p>
        </div>
      )}

      {editing && card && (
        <FamilyMemberDialog
          member={editing}
          save={(body) => (editing.id
            ? receptionApi.updateFamily(card.patient.id, editing.id, body)
            : receptionApi.addFamily(card.patient.id, body))}
          onClose={() => setEditing(null)}
          onDone={(saved) => {
            setEditing(null)
            if (!editing.id) pick(saved.id)
            else reload()
          }}
        />
      )}

      {resetting && card && <PatientPasswordDialog initialPatient={card.patient} onClose={() => setResetting(false)} />}

      {booking && card && (
        <NewAppointmentDialog
          doctors={doctors?.content ?? []}
          initialPatient={card.patient}
          initialMemberId={memberId}
          onClose={() => setBooking(false)}
          onDone={(a) => {
            setBooking(false)
            setNotice(t("{0} {1} ga yozildi ({2})", { 0: a.patientName, 1: formatDateTime(a.startAt), 2: a.doctorName }))
            if (a.familyMemberId !== memberId) pick(a.familyMemberId)
            else reload()
          }}
        />
      )}
    </div>
  )
}

function HealthSummary({ health }) {
  if (!health?.filled) return <p className="muted">{t("Sog'liq profili to'ldirilmagan.")}</p>
  const rh = health.rh === 'POSITIVE' ? '+' : health.rh === 'NEGATIVE' ? '−' : ''
  const rows = [
    [t("Tug'ilgan sana"), health.birthDate && formatDate(health.birthDate)],
    [t("Jinsi"), health.gender === 'MALE' ? t("Erkak") : health.gender === 'FEMALE' ? t("Ayol") : null],
    [t("Qon guruhi"), health.bloodGroup && `${health.bloodGroup}${rh}`],
    [t("Bo'yi (sm)"), health.heightCm],
    [t("Vazni (kg)"), health.weightKg],
    [t("Allergiya"), health.allergies],
    [t("Surunkali kasalliklar"), health.chronicConditions],
    [t("Doimiy qabul qiladigan dorilar"), health.currentMedications],
    [t("Qo'shimcha izoh"), health.notes],
  ].filter(([, v]) => v !== null && v !== undefined && v !== '')
  return (
    <dl className="info-list">
      {rows.map(([k, v]) => (
        <div key={k}>
          <dt>{k}</dt>
          <dd>{v}</dd>
        </div>
      ))}
    </dl>
  )
}
