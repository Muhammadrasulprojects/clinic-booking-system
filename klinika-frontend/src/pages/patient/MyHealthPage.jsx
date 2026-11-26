import { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { appointmentApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Alert from '../../components/Alert.jsx'
import Loading from '../../components/Loading.jsx'
import RecordsTabs from '../../components/RecordsTabs.jsx'
import HealthProfile, { HealthBanner } from '../../components/HealthProfile.jsx'
import { FollowUpsBlock } from '../../components/PatientBlocks.jsx'
import { formatDate, formatLongDate, formatSum } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/** Tibbiy kartaning bosh sahifasi: sog'liq holati, keyingi qadamlar va barcha hodisalar tartib bilan. */
export default function MyHealthPage() {
  const { data: records, error } = useLoad(() => appointmentApi.records(), [], 'my:records')
  const { data: labs } = useLoad(() => appointmentApi.labResults(), [], 'my:labs')
  const { data: certs } = useLoad(() => appointmentApi.certificates().catch(() => []), [])
  const { data: referrals } = useLoad(() => appointmentApi.referrals().catch(() => []), [])
  const { data: health, reload: reloadHealth } = useLoad(() => appointmentApi.healthProfile(null).catch(() => null), [])
  const [editing, setEditing] = useState(false)
  const [dlError, setDlError] = useState(null)

  const timeline = useMemo(() => {
    const items = []
    ;(records ?? []).forEach((r) => items.push({ kind: 'visit', at: r.visitAt, id: `r${r.id}`, data: r }))
    ;(labs ?? []).forEach((l) => items.push({ kind: 'lab', at: l.createdAt, id: `l${l.id}`, data: l }))
    ;(certs ?? []).forEach((c) => items.push({ kind: 'doc', at: c.issuedAt, id: `c${c.id}`, data: c }))
    return items.sort((a, b) => String(b.at).localeCompare(String(a.at))).slice(0, 30)
  }, [records, labs, certs])

  const openReferrals = (referrals ?? []).filter((r) => r.status === 'OPEN')
  const download = (fn) => fn().catch((e) => setDlError(e.message))

  return (
    <div className="container page narrow">
      <RecordsTabs />
      <div className="page-head"><h1>{t('Mening salomatligim')}</h1></div>
      <p className="muted measure">{t("Bu yerda sog'lig'ingiz haqidagi hamma narsa bir joyda: ma'lumotlaringiz, shifokor tavsiyalari va hujjatlar.")}</p>
      <Alert>{error?.message}</Alert>
      <Alert onClose={() => setDlError(null)}>{dlError}</Alert>

      <section className="panel">
        <div className="section-head">
          <h2 className="h3">{t("Sog'liq ma'lumotlarim")}</h2>
          <button type="button" className="btn btn-ghost btn-sm" onClick={() => setEditing((v) => !v)}>
            {editing ? t('Yopish') : health?.filled ? t("O'zgartirish") : t("To'ldirish")}
          </button>
        </div>
        <HealthBanner profile={health} />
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

      {(openReferrals.length > 0) && (
        <section className="panel" aria-labelledby="refs-title">
          <h2 id="refs-title" className="h3">{t("Sizga berilgan yo'llanmalar")}</h2>
          <ul className="plain-list">
            {openReferrals.map((r) => (
              <li key={r.id} className="plain-row">
                <span className="grow">
                  <strong>{t(r.specialtyName)}</strong>{r.toDoctorName && ` · ${r.toDoctorName}`}
                  {r.urgent && <span className="badge badge-danger">{t('Shoshilinch')}</span>}
                  <br /><span className="muted small">{r.reason} · {r.fromDoctor}</span>
                </span>
                <Link className="btn btn-primary btn-sm"
                  to={r.toDoctorId ? `/doctors/${r.toDoctorId}` : `/doctors?specialtyId=${r.specialtyId}`}>{t('Yozilish')}</Link>
              </li>
            ))}
          </ul>
        </section>
      )}

      <FollowUpsBlock />
      <PackagesBlock />

      <section aria-labelledby="tl-title">
        <h2 id="tl-title" className="h3">{t('Tarix')}</h2>
        {!records || !labs ? <Loading /> : timeline.length === 0 ? (
          <p className="muted">{t("Hali yozuvlar yo'q. Qabuldan keyin shu yerda paydo bo'ladi.")} <Link to="/doctors">{t('Qabulga yozilish')}</Link></p>
        ) : (
          <ul className="timeline">
            {timeline.map((x) => (
              <li key={x.id} className={x.kind === 'lab' ? 'tl-lab' : x.kind === 'doc' ? 'tl-doc' : ''}>
                {x.kind === 'visit' && (
                  <>
                    <strong>{formatLongDate(x.data.visitAt)}</strong>
                    <div>{x.data.doctorName}, {t(x.data.specialtyName)}</div>
                    {x.data.diagnosis && <div><span className="muted">{t('Tashxis')}:</span> {x.data.diagnosis}</div>}
                    {x.data.recommendations && <div><span className="muted">{t('Shifokor tavsiyasi')}:</span> {x.data.recommendations}</div>}
                    {x.data.items?.length > 0 && (
                      <div><span className="muted">{t('Dorilar')}:</span> {x.data.items.map((i) => i.drugName).join(', ')}</div>
                    )}
                    <Link className="small" to={`/my/records#visit-${x.data.appointmentId}`}>{t("To'liq xulosa")}</Link>
                  </>
                )}
                {x.kind === 'lab' && (
                  <>
                    <strong>{formatDate(x.data.createdAt)}</strong>
                    <div>{t('Tahlil')}: {x.data.title}</div>
                    <button type="button" className="link-btn small" onClick={() => download(() => appointmentApi.labFile(x.data))}>{t('Yuklab olish')}</button>
                  </>
                )}
                {x.kind === 'doc' && (
                  <>
                    <strong>{formatDate(x.data.issuedAt)}</strong>
                    <div>{x.data.title} <span className="muted small">№ {x.data.number}</span>
                      {x.data.revoked && <span className="badge badge-danger">{t('Bekor qilingan')}</span>}</div>
                    {!x.data.revoked && (
                      <button type="button" className="link-btn small" onClick={() => download(() => appointmentApi.certificatePdf(x.data))}>{t('PDF yuklab olish')}</button>
                    )}
                  </>
                )}
              </li>
            ))}
          </ul>
        )}
      </section>

      <InviteBlock />
    </div>
  )
}

function PackagesBlock() {
  const { data } = useLoad(() => appointmentApi.myPackages().catch(() => []), [])
  const active = (data ?? []).filter((p) => p.status === 'ACTIVE')
  if (active.length === 0) return null
  return (
    <section className="panel" aria-labelledby="pk-title">
      <h2 id="pk-title" className="h3">{t('Mening paketlarim')}</h2>
      <ul className="plain-list">
        {active.map((p) => (
          <li key={p.id} className="plain-row">
            <span className="grow">
              <strong>{p.name}</strong>
              <br /><span className="muted small">
                {p.items.map((i) => `${i.serviceName}: ${i.total - i.used}/${i.total}`).join(' · ')} · {t('amal qiladi')}: {formatDate(p.expiresOn)}
              </span>
            </span>
            <span className="badge badge-confirmed">{p.remaining} {t('ta qoldi')}</span>
          </li>
        ))}
      </ul>
      <p className="muted small">{t("Paketdan foydalanish uchun qabulda registratorga ayting.")}</p>
    </section>
  )
}

function InviteBlock() {
  const { data } = useLoad(() => appointmentApi.invite().catch(() => null), [])
  const [copied, setCopied] = useState(false)
  if (!data) return null
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(data.code)
      setCopied(true)
    } catch { /* clipboard bo'lmasa, kod ekranda turibdi */ }
  }
  return (
    <section className="panel" aria-labelledby="inv-title">
      <h2 id="inv-title" className="h3">{t("Do'stingizni taklif qiling")}</h2>
      <p className="muted">
        {t("Do'stingiz ro'yxatdan o'tayotganda shu kodni kiritsa va birinchi qabuli uchun to'lasa, ikkalangizga {p}% chegirma kuponi beriladi.", { p: data.percent })}
      </p>
      <p><span className="code-box">{data.code}</span>{' '}
        <button type="button" className="btn btn-ghost btn-sm" onClick={copy}>{copied ? t('Nusxalandi') : t('Nusxalash')}</button></p>
      <p className="muted small">{t('Taklif qilinganlar')}: {data.invited} · {t('Mukofot olingan')}: {data.rewarded}</p>
      {data.coupons?.length > 0 && (
        <>
          <h3 className="h4">{t('Kuponlarim')}</h3>
          <ul className="plain-list">
            {data.coupons.map((c) => (
              <li key={c.code} className="plain-row">
                <span className="code-box" style={{ fontSize: '1rem' }}>{c.code}</span>
                <span className="grow muted small">
                  {c.kind === 'PERCENT' ? `${Number(c.value)}%` : formatSum(c.value)}
                  {c.maxDiscount && ` (${t('eng ko\'pi')} ${formatSum(c.maxDiscount)})`} · {t('muddati')}: {formatDate(c.validTo)}
                </span>
              </li>
            ))}
          </ul>
          <p className="muted small">{t('Kuponni registratorga ayting: to\'lov paytida qo\'llaydi.')}</p>
        </>
      )}
    </section>
  )
}
