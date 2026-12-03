import { useState } from 'react'
import { Link } from 'react-router-dom'
import { appointmentApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Alert from '../../components/Alert.jsx'
import Loading from '../../components/Loading.jsx'
import RecordsTabs from '../../components/RecordsTabs.jsx'
import RecordView from '../../components/RecordView.jsx'
import HealthProfile, { HealthBanner } from '../../components/HealthProfile.jsx'
import { formatLongDate, toISODate } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/**
 * Tibbiy kartaning birinchi sahifasi. Bemor ochganda uch savolga javob oladi:
 * hozir nima qilishim kerak, oxirgi marta shifokor nima dedi, va mening asosiy ma'lumotlarim.
 */
export default function MyHealthPage() {
  const { data: records, error } = useLoad(() => appointmentApi.records(), [], 'my:records')
  const { data: health, reload: reloadHealth } = useLoad(() => appointmentApi.healthProfile(null).catch(() => null), [])
  const [editing, setEditing] = useState(false)
  const [dlError, setDlError] = useState(null)
  const last = records?.[0]

  const downloadLast = () => appointmentApi.recordPdf(last.appointmentId).catch((e) => setDlError(e.message))

  return (
    <div className="container page narrow">
      <RecordsTabs />
      <div className="page-head"><h1>{t('Tibbiy karta')}</h1></div>
      <Alert>{error?.message}</Alert>
      <Alert onClose={() => setDlError(null)}>{dlError}</Alert>
      <HealthBanner profile={health} />

      <TodoBlock />

      <section className="stack-sm" aria-labelledby="last-title">
        <div className="section-head">
          <h2 id="last-title" className="h3">{t('Oxirgi tashrif')}</h2>
          {records?.length > 1 && (
            <Link to="/my/records" className="btn btn-ghost btn-sm">
              {t('Barcha tashriflar')} ({records.length})
            </Link>
          )}
        </div>
        {!records ? <Loading /> : !last ? (
          <p className="muted">
            {t("Hali tashrif yo'q. Qabuldan keyin shifokor xulosasi shu yerda paydo bo'ladi.")}{' '}
            <Link to="/doctors">{t('Qabulga yozilish')}</Link>
          </p>
        ) : (
          <RecordView record={last}
            actions={<button type="button" className="btn btn-ghost btn-sm" onClick={downloadLast}>{t('PDF yuklab olish')}</button>} />
        )}
      </section>

      <section className="panel">
        <div className="section-head">
          <h2 className="h3">{t("Sog'liq ma'lumotlarim")}</h2>
          <button type="button" className="btn btn-ghost btn-sm" onClick={() => setEditing((v) => !v)}>
            {editing ? t('Yopish') : health?.filled ? t("O'zgartirish") : t("To'ldirish")}
          </button>
        </div>
        {!editing && !health?.filled && (
          <p className="hint-box">{t("Qon guruhi va allergiyangizni yozib qo'ysangiz, shifokor sizni xavfsizroq davolaydi. 1 daqiqa vaqt oladi.")}</p>
        )}
        {!editing && health?.filled && (
          <dl className="dl-grid">
            {health.bloodGroup && <><dt>{t('Qon guruhi')}</dt><dd>{health.bloodGroup}{health.rh === 'POSITIVE' ? ' (+)' : health.rh === 'NEGATIVE' ? ' (−)' : ''}</dd></>}
            {health.heightCm && <><dt>{t("Bo'yi")}</dt><dd>{health.heightCm} {t('sm')}</dd></>}
            {health.weightKg && <><dt>{t('Vazni')}</dt><dd>{health.weightKg} {t('kg')}</dd></>}
            {health.currentMedications && <><dt>{t('Doimiy dorilar')}</dt><dd>{health.currentMedications}</dd></>}
          </dl>
        )}
        {editing && (
          <HealthProfile deps={[]} onSaved={reloadHealth}
            api={{ get: () => appointmentApi.healthProfile(null), save: (d) => appointmentApi.saveHealthProfile(null, d) }} />
        )}
      </section>
    </div>
  )
}

/**
 * "Hozir nima qilish kerak": bugungi dorilar, topshirilmagan tahlillar, yo'llanmalar va qayta qabullar.
 * Har bir qatorda bitta aniq amal. Hech narsa bo'lmasa, shuni aytadi.
 */
function TodoBlock() {
  const today = toISODate(new Date())
  const { data: meds } = useLoad(() => appointmentApi.medications().catch(() => []), [], 'my:medications')
  const { data: orders } = useLoad(() => appointmentApi.orders().catch(() => []), [])
  const { data: referrals } = useLoad(() => appointmentApi.referrals().catch(() => []), [])
  const { data: followUps } = useLoad(() => appointmentApi.followUps().catch(() => []), [])
  if (!meds || !orders || !referrals || !followUps) return null

  const todayMeds = meds.filter((p) => p.enabled && p.startDate <= today && p.endDate >= today)
  const labs = orders.filter((o) => o.kind === 'LAB' && (o.status === 'ORDERED' || o.status === 'IN_PROGRESS'))
  const refs = [
    ...referrals.filter((r) => r.status === 'OPEN').map((r) => ({
      id: `r${r.id}`, title: t(r.specialtyName), who: r.toDoctorName, why: r.reason, urgent: r.urgent,
      to: r.toDoctorId ? `/doctors/${r.toDoctorId}` : `/doctors?specialtyId=${r.specialtyId}`,
    })),
    ...orders.filter((o) => o.kind === 'REFERRAL' && o.status !== 'DONE' && o.status !== 'CANCELLED').map((o) => ({
      id: `o${o.id}`, title: o.targetSpecialtyName ?? o.title, who: null, why: o.note, urgent: false, to: '/doctors',
    })),
  ]
  const empty = todayMeds.length + labs.length + refs.length + followUps.length === 0

  return (
    <section className="panel todo" aria-labelledby="todo-title">
      <h2 id="todo-title" className="h3">{t('Hozir nima qilish kerak')}</h2>
      {empty ? (
        <p className="muted">{t("Hozircha shifokor topshiriqlari yo'q.")}</p>
      ) : (
        <ul className="todo-list">
          {todayMeds.length > 0 && (
            <li>
              <span className="todo-kind is-med">{t('Dori')}</span>
              <div className="grow">
                <strong>{t('Bugun ichiladigan dorilar')}</strong>
                <ul className="todo-sub">
                  {todayMeds.map((p) => (
                    <li key={p.id}>{p.drugName}{p.dosage && ` ${p.dosage}`}: {p.times.join(', ')}</li>
                  ))}
                </ul>
              </div>
              <Link to="/my/medications" className="btn btn-ghost btn-sm">{t('Dorilar')}</Link>
            </li>
          )}
          {labs.map((o) => (
            <li key={`lab${o.id}`}>
              <span className="todo-kind is-lab">{t('Tahlil')}</span>
              <div className="grow">
                <strong>{o.status === 'ORDERED' ? t('Tahlil topshiring: {0}', { 0: o.title }) : t('Tahlil tayyorlanmoqda: {0}', { 0: o.title })}</strong>
                <div className="muted small">{o.doctorName}{o.note && ` · ${o.note}`}</div>
              </div>
            </li>
          ))}
          {refs.map((r) => (
            <li key={r.id}>
              <span className="todo-kind is-ref">{t("Yo'llanma")}</span>
              <div className="grow">
                <strong>{t("Mutaxassisga boring: {0}", { 0: r.title })}</strong>
                {r.urgent && <span className="badge badge-danger">{t('Shoshilinch')}</span>}
                <div className="muted small">{[r.who, r.why].filter(Boolean).join(' · ')}</div>
              </div>
              <Link to={r.to} className="btn btn-primary btn-sm">{t('Yozilish')}</Link>
            </li>
          ))}
          {followUps.map((f) => (
            <li key={`f${f.id}`}>
              <span className="todo-kind is-visit">{t('Qabul')}</span>
              <div className="grow">
                <strong>{t('Qayta qabul: {0}', { 0: formatLongDate(f.dueDate) })}</strong>
                <div className="muted small">{f.doctorName}, {t(f.specialtyName)}{f.note && ` · ${f.note}`}</div>
              </div>
              <Link to={`/doctors/${f.doctorId}`} className="btn btn-primary btn-sm">{t('Yozilish')}</Link>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
