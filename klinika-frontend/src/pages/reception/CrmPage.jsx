import { useState } from 'react'
import { Link } from 'react-router-dom'
import { crmApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import Loading from '../../components/Loading.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Modal from '../../components/Modal.jsx'
import { formatDate, formatDateTime, toISODate } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

const SEGMENTS = {
  FOLLOWUP: { title: t("Qayta qabulga kelishi kerak"), hint: t("Shifokor qayta ko'rikni tavsiya qilgan, lekin hali yozilmagan."), msg: t("Hurmatli {name}, shifokor tavsiyasiga ko'ra qayta ko'rikka kelishingiz kerak. Qulay vaqtga yozilish uchun bog'laning.") },
  LAPSED: { title: t("Uzoq kelmaganlar"), hint: t("Oxirgi tashrifdan beri uzoq vaqt o'tgan."), msg: t("Hurmatli {name}, sizni BaxaMed klinikasida ko'rmaganimizga ancha bo'ldi. Profilaktik ko'rikdan o'tishni tavsiya etamiz.") },
  NOSHOW: { title: t("Kelmay qolganlar"), hint: t("Yozilgan, lekin kelmagan bemorlar."), msg: t("Hurmatli {name}, qabulingizga kelmadingiz. Yangi vaqtga yozilishni xohlaysizmi?") },
  DEBT: { title: t("Qarzdorlar"), hint: t("To'lanmagan hisoblari bor."), msg: t("Hurmatli {name}, klinikada to'lanmagan hisobingiz bor. Iltimos, qulay vaqtda to'lovni amalga oshiring.") },
  BIRTHDAY: { title: t("Tug'ilgan kunlar (shu hafta)"), hint: t("Tabriklash uchun."), msg: t("Hurmatli {name}, tug'ilgan kuningiz bilan tabriklaymiz! Sog'lik tilaymiz. BaxaMed klinikasi.") },
  NEW: { title: t("Yangi bemorlar"), hint: t("So'nggi 14 kunda ro'yxatdan o'tgan."), msg: t("Hurmatli {name}, BaxaMed klinikasiga xush kelibsiz! Savollar bo'lsa, yordam beramiz.") },
}
const OUTCOME = { REACHED: t("Gaplashildi"), NO_ANSWER: t("Javob bermadi"), BOOKED: t("Yozildi"), DECLINED: t("Rad etdi"), LATER: t("Keyinroq"), NOTE: t("Izoh") }

/** Mijozlar bilan ishlash: kimga qo'ng'iroq qilish kerakligini tizim o'zi ko'rsatadi. */
export default function CrmPage() {
  const [segment, setSegment] = useState('FOLLOWUP')
  const [days, setDays] = useState(180)
  const { data: summary, reload: reloadSummary } = useLoad(() => crmApi.summary(days), [days], 'crm:summary')
  const { data, error, loading, reload } = useLoad(() => crmApi.segment(segment, days), [segment, days], 'crm:segment')
  const { data: refs } = useLoad(() => crmApi.referrals().catch(() => []), [])
  const [contact, setContact] = useState(null)
  const seg = SEGMENTS[segment]

  return (
    <div className="container page">
      <h1>{t("Mijozlar bilan ishlash")}</h1>
      <p className="muted measure">{t("Kategoriyani tanlang: ro'yxatdagi bemorlarga qo'ng'iroq qiling yoki Telegram orqali yozing, natijani belgilab boring.")}</p>

      <div className="grid-2 seg-grid">
        {Object.entries(SEGMENTS).map(([key, s]) => (
          <button key={key} type="button" className={`seg-card${segment === key ? ' is-active' : ''}`} onClick={() => setSegment(key)}>
            <strong>{summary?.counts?.[key] ?? '·'}</strong>
            <span>{s.title}</span>
          </button>
        ))}
      </div>

      {refs?.length > 0 && (
        <section className="panel">
          <h2 className="h3">{t("Yo'llanma olgan, lekin yozilmaganlar ({0})", { 0: refs.length })}</h2>
          <ul className="plain-list">
            {refs.map((r) => (
              <li key={r.id} className="plain-row">
                <span className="grow">
                  <strong>{r.personName}</strong> <span className="muted">{r.patientPhone}</span>
                  {r.urgent && <span className="badge badge-danger">{t("Shoshilinch")}</span>}
                  <br /><span className="muted small">{t(r.specialtyName)}{r.toDoctorName && ` · ${r.toDoctorName}`} — {r.reason} ({r.fromDoctor})</span>
                </span>
                {r.patientPhone && <a className="btn btn-ghost btn-sm" href={`tel:${r.patientPhone.replace(/\s/g, '')}`}>{t("Qo'ng'iroq")}</a>}
              </li>
            ))}
          </ul>
        </section>
      )}

      <section className="panel">
        <div className="toolbar">
          <div><h2 className="h3">{seg.title}</h2><p className="muted small">{seg.hint}</p></div>
          {segment === 'LAPSED' && (
            <Field label={t("Necha kundan beri kelmagan")} name="days" as="select" value={days} onChange={(e) => setDays(Number(e.target.value))}>
              {[90, 180, 270, 365].map((d) => <option key={d} value={d}>{t("{0} kun", { 0: d })}</option>)}
            </Field>
          )}
        </div>
        <Alert>{error?.message}</Alert>
        {loading && !data ? <Loading /> : data?.length === 0 ? <EmptyState title={t("Bu ro'yxat bo'sh")} /> : (
          <ul className="plain-list">
            {data?.map((r) => (
              <li key={r.patientId} className="plain-row request-row">
                <span className="grow">
                  <strong>{r.name}</strong> {r.phone && <a href={`tel:${r.phone.replace(/\s/g, '')}`} className="muted">{r.phone}</a>}
                  <br /><span className="muted small">
                    {r.detail}
                    {r.lastContactAt && t(" · oxirgi aloqa: {0} ({1})", { 0: formatDateTime(r.lastContactAt), 1: OUTCOME[r.lastContactOutcome] ?? '' })}
                    {r.nextContactOn && t(" · qayta aloqa: {0}", { 0: formatDate(r.nextContactOn) })}
                  </span>
                </span>
                <button type="button" className="btn btn-primary btn-sm" onClick={() => setContact(r)}>{t("Aloqa")}</button>
              </li>
            ))}
          </ul>
        )}
      </section>
      <p className="muted small">{t("Bemorni qabulga yozish uchun")}{' '}<Link to="/reception">{t("Registratura")}</Link>{' '}{t("sahifasidan foydalaning.")}</p>
      {contact && (
        <ContactDialog row={contact} segment={segment} template={seg.msg} onClose={() => setContact(null)}
          onDone={() => { setContact(null); reload(); reloadSummary() }} />
      )}
    </div>
  )
}

function ContactDialog({ row, segment, template, onClose, onDone }) {
  const [tab, setTab] = useState('log')
  const { data: history } = useLoad(() => crmApi.contacts(row.patientId), [row.patientId])
  const [form, setForm] = useState({ channel: 'CALL', outcome: 'REACHED', note: '', nextContactOn: '' })
  const [text, setText] = useState(template.replace('{name}', row.name.split(' ')[0]))
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.value })

  const run = async (fn) => {
    setBusy(true)
    setError(null)
    try {
      await fn()
      onDone()
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal title={row.name} onClose={onClose}>
      <div className="stack">
        <div className="tabs" role="tablist">
          <button type="button" role="tab" aria-selected={tab === 'log'} className={`tab${tab === 'log' ? ' is-active' : ''}`} onClick={() => setTab('log')}>{t("Natijani yozish")}</button>
          <button type="button" role="tab" aria-selected={tab === 'msg'} className={`tab${tab === 'msg' ? ' is-active' : ''}`} onClick={() => setTab('msg')}>{t("Telegram xabar")}</button>
        </div>
        <Alert>{error}</Alert>
        {tab === 'log' ? (
          <form className="stack" onSubmit={(e) => { e.preventDefault(); run(() => crmApi.log({ patientId: row.patientId, ...form, reason: segment, note: form.note || null, nextContactOn: form.nextContactOn || null })) }}>
            <div className="grid-2">
              <Field label={t("Qanday bog'lanildi")} name="channel" as="select" value={form.channel} onChange={onChange}>
                <option value="CALL">{t("Qo'ng'iroq")}</option><option value="TELEGRAM">{t("Telegram")}</option><option value="VISIT">{t("Yuzma-yuz")}</option><option value="NOTE">{t("Faqat izoh")}</option>
              </Field>
              <Field label={t("Natija")} name="outcome" as="select" value={form.outcome} onChange={onChange}>
                {Object.entries(OUTCOME).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
              </Field>
            </div>
            <Field label={t("Izoh")} name="note" as="textarea" rows={2} maxLength={500} value={form.note} onChange={onChange} />
            <Field label={t("Qachon qayta bog'lanish")} name="nextContactOn" type="date" min={toISODate(new Date())} value={form.nextContactOn} onChange={onChange} />
            <div><button type="submit" className="btn btn-primary" disabled={busy}>{t("Saqlash")}</button></div>
          </form>
        ) : (
          <form className="stack" onSubmit={(e) => { e.preventDefault(); run(() => crmApi.message({ patientId: row.patientId, text: text.trim(), reason: segment })) }}>
            {!row.telegram && <Alert tone="info">{t("Bemor Telegramni ulamagan: xabar yuborib bo'lmaydi. Qo'ng'iroq qiling.")}</Alert>}
            <Field label={t("Xabar matni")} name="text" as="textarea" rows={4} maxLength={1000} value={text} onChange={(e) => setText(e.target.value)} />
            <div><button type="submit" className="btn btn-primary" disabled={busy || !row.telegram || !text.trim()}>{t("Yuborish")}</button></div>
          </form>
        )}
        {history?.length > 0 && (
          <div>
            <h3 className="h4">{t("Oldingi aloqalar")}</h3>
            <ul className="plain-list">
              {history.map((h) => (
                <li key={h.id} className="plain-row">
                  <span className="grow small">{formatDateTime(h.createdAt)} · {h.byName} · {OUTCOME[h.outcome]}{h.note && ` · ${h.note}`}</span>
                </li>
              ))}
            </ul>
          </div>
        )}
      </div>
    </Modal>
  )
}
