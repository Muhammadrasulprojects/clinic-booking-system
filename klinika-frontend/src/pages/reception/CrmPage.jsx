import { useState } from 'react'
import { crmApi, doctorApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import Loading from '../../components/Loading.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Modal from '../../components/Modal.jsx'
import NewAppointmentDialog from './NewAppointmentDialog.jsx'
import PatientLink from '../../components/PatientLink.jsx'
import { formatDate, formatDateTime, toISODate } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

// Tartib: eng muhimidan (shifokor tavsiyasi, kelmay qolgan) eng yengiliga (tabrik)
const SEGMENTS = {
  TOMORROW: { title: t("Ertangi qabullar"), hint: t("Ertaga qabuli bor bemorlar: qo'ng'iroq qilib, kelishini tasdiqlang (kelmay qolishlar kamayadi)."), msg: t("Hurmatli {name}, ertaga BaxaMed klinikasida qabulingiz bor. Kela olasizmi? Vaqt mos kelmasa, javob yozing — boshqa vaqtga ko'chiramiz.") },
  FOLLOWUP: { title: t("Qayta ko'rikka kelmaganlar"), hint: t("Shifokor qayta ko'rikni tavsiya qilgan, muddati o'tgan, lekin bemor hali yozilmagan."), msg: t("Hurmatli {name}, shifokor tavsiyasiga ko'ra qayta ko'rikka kelishingiz kerak. Qulay vaqtga yozilish uchun bog'laning.") },
  NOSHOW: { title: t("Kelmay qolganlar"), hint: t("So'nggi 30 kunda qabulga yozilib, kelmagan va qayta yozilmagan bemorlar."), msg: t("Hurmatli {name}, qabulingizga kelmadingiz. Yangi vaqtga yozilishni xohlaysizmi?") },
  DEBT: { title: t("Qarzdorlar"), hint: t("Kecha yoki undan oldin to'lanmay qolgan hisoblari bor bemorlar."), msg: t("Hurmatli {name}, klinikada to'lanmagan hisobingiz bor. Iltimos, qulay vaqtda to'lovni amalga oshiring.") },
  NEVER: { title: t("Yozilmagan yangi akkauntlar"), hint: t("So'nggi 60 kunda ro'yxatdan o'tgan, lekin hali birorta qabulga yozilmagan bemorlar: yordam taklif qiling."), msg: t("Hurmatli {name}, BaxaMed klinikasida ro'yxatdan o'tganingiz uchun rahmat! Qabulga yozilishda yordam kerakmi? Qulay vaqtni aytsangiz, yozib qo'yamiz.") },
  LAPSED: { title: t("Uzoq kelmaganlar"), hint: t("Oxirgi tashrifdan beri uzoq vaqt o'tgan va oldinda qabuli yo'q bemorlar."), msg: t("Hurmatli {name}, sizni BaxaMed klinikasida ko'rmaganimizga ancha bo'ldi. Profilaktik ko'rikdan o'tishni tavsiya etamiz.") },
  BIRTHDAY: { title: t("Tug'ilgan kunlar"), hint: t("Bugundan boshlab 7 kun ichida tug'ilgan kuni bo'lganlar (oila a'zolari ham)."), msg: t("Hurmatli {name}, tug'ilgan kuningiz bilan tabriklaymiz! Sog'lik tilaymiz. BaxaMed klinikasi.") },
  NEW: { title: t("Yangi bemorlar"), hint: t("So'nggi 30 kunda birinchi marta qabulda bo'lganlar: qabul qanday o'tganini so'rang."), msg: t("Hurmatli {name}, BaxaMed klinikasiga xush kelibsiz! Savollar bo'lsa, yordam beramiz.") },
}
const OUTCOME = { REACHED: t("Gaplashildi"), NO_ANSWER: t("Javob bermadi"), BOOKED: t("Qabulga yozildi"), DECLINED: t("Rad etdi"), LATER: t("Keyinroq bog'lanish"), NOTE: t("Xabar yuborildi") }
const CHANNEL = { CALL: t("Qo'ng'iroq"), TELEGRAM: t("Telegram"), VISIT: t("Yuzma-yuz"), NOTE: t("Faqat izoh") }
// Natija tugmalari (tartibi bilan)
const RESULTS = ['REACHED', 'NO_ANSWER', 'BOOKED', 'DECLINED', 'LATER']

/**
 * Mijozlar bilan ishlash. Qoida oddiy: tizim kimga qo'ng'iroq qilish kerakligini ro'yxatda ko'rsatadi,
 * registrator bog'lanib natijani belgilaydi va bemor ro'yxatdan chiqadi. "Javob bermadi" bo'lsa ro'yxatda qoladi,
 * "Keyinroq bog'lanish" sanasi kelganda yana chiqadi.
 */
export default function CrmPage() {
  const [segment, setSegment] = useState('TOMORROW')
  const [q, setQ] = useState('')
  const [days, setDays] = useState(180)
  const [withDone, setWithDone] = useState(false)
  const { data: summary, reload: reloadSummary } = useLoad(() => crmApi.summary(days), [days], 'crm:summary')
  const { data, error, loading, reload } = useLoad(() => crmApi.segment(segment, days, withDone), [segment, days, withDone], 'crm:segment')
  const { data: refs } = useLoad(() => crmApi.referrals().catch(() => []), [])
  const [contact, setContact] = useState(null)
  const [done, setDone] = useState(null)
  const seg = SEGMENTS[segment]
  // Ro'yxat ichida tezkor qidiruv: ism yoki telefon raqami bo'yicha (raqamdagi bo'shliqlar e'tiborga olinmaydi)
  const needle = q.trim().toLowerCase().replace(/\s+/g, '')
  const shown = (data ?? []).filter((r) => !needle
    || r.name?.toLowerCase().replace(/\s+/g, '').includes(needle) || r.phone?.replace(/\s+/g, '').includes(needle))

  const finished = (name) => {
    setContact(null)
    setDone(t("{0}: natija saqlandi.", { 0: name }))
    reload()
    reloadSummary()
  }

  return (
    <div className="container page">
      <h1>{t("Mijozlar bilan ishlash")}</h1>
      <ol className="muted measure crm-steps">
        <li>{t("Ro'yxatni tanlang (raqam — nechta bemorga bog'lanish kerak).")}</li>
        <li>{t("Bemorga qo'ng'iroq qiling (raqamni bossangiz telefon o'zi teradi) yoki Telegram orqali yozing.")}</li>
        <li>{t("Natijani belgilang: bemor ro'yxatdan chiqadi. \"Javob bermadi\" bo'lsa, ro'yxatda qoladi.")}</li>
      </ol>

      <div className="grid-2 seg-grid">
        {Object.entries(SEGMENTS).map(([key, s]) => (
          <button key={key} type="button" className={`seg-card${segment === key ? ' is-active' : ''}`}
            aria-pressed={segment === key} onClick={() => { setSegment(key); setDone(null); setQ('') }}>
            <strong>{summary?.counts?.[key] ?? '·'}</strong>
            <span>{s.title}</span>
          </button>
        ))}
      </div>

      <Alert tone="success" onClose={() => setDone(null)}>{done}</Alert>

      <section className="panel">
        <div className="toolbar">
          <div><h2 className="h3">{seg.title}</h2><p className="muted small">{seg.hint}</p></div>
          <div className="row-actions">
            {segment === 'LAPSED' && (
              <Field label={t("Necha kundan beri kelmagan")} name="days" as="select" value={days} onChange={(e) => setDays(Number(e.target.value))}>
                {[90, 180, 270, 365].map((d) => <option key={d} value={d}>{t("{0} kun", { 0: d })}</option>)}
              </Field>
            )}
            <label className="checkbox">
              <input type="checkbox" checked={withDone} onChange={(e) => setWithDone(e.target.checked)} />
              {t("Bog'lanilganlarni ham ko'rsatish")}
            </label>
          </div>
        </div>
        <Alert>{error?.message}</Alert>
        {data?.length > 5 && (
          <Field label={t("Ro'yxatdan qidirish")} name="crm-q" type="search" value={q} placeholder={t("Ism yoki telefon")}
            onChange={(e) => setQ(e.target.value)} />
        )}
        {loading && !data ? <Loading /> : data?.length === 0 ? (
          <EmptyState title={t("Hammasi bajarilgan")}>{t("Bu ro'yxatda bog'lanish kerak bo'lgan bemor yo'q.")}</EmptyState>
        ) : shown.length === 0 ? (
          <EmptyState title={t("Hech narsa topilmadi")} />
        ) : (
          <ul className="plain-list crm-list">
            {shown.map((r, i) => (
              <li key={`${r.patientId}-${i}`} className={`plain-row request-row crm-row${r.done ? ' is-done' : ''}`}>
                <span className="grow">
                  <PatientLink patientId={r.patientId}><strong>{r.name}</strong></PatientLink>{' '}
                  {r.telegram && <span className="badge badge-muted" title={t("Telegram ulangan")}>Telegram</span>}
                  {r.done && <span className="badge badge-confirmed">{t("Bog'lanilgan")}</span>}
                  <br /><span className="small">{r.detail}</span>
                  {r.lastContactAt && (
                    <span className="muted small">
                      {' · '}{t("oxirgi aloqa: {0} — {1}", { 0: formatDateTime(r.lastContactAt), 1: OUTCOME[r.lastContactOutcome] ?? '' })}
                      {r.nextContactOn && t(", qayta bog'lanish: {0}", { 0: formatDate(r.nextContactOn) })}
                    </span>
                  )}
                </span>
                <span className="row-actions crm-actions">
                  {r.phone && (
                    <a className="btn btn-ghost btn-sm" href={`tel:${r.phone.replace(/\s/g, '')}`} title={t("Qo'ng'iroq")}>
                      {r.phone}
                    </a>
                  )}
                  <button type="button" className={`btn btn-sm ${r.done ? 'btn-ghost' : 'btn-primary'}`} onClick={() => setContact(r)}>
                    {t("Natijani belgilash")}
                  </button>
                </span>
              </li>
            ))}
          </ul>
        )}
      </section>

      {refs?.length > 0 && (
        <section className="panel">
          <h2 className="h3">{t("Yo'llanma olgan, lekin yozilmaganlar ({0})", { 0: refs.length })}</h2>
          <p className="muted small">{t("Shifokor boshqa mutaxassisga yo'llagan, bemor hali yozilmagan.")}</p>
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

      {contact && (
        <ContactDialog row={contact} segment={segment} template={seg.msg} onClose={() => setContact(null)}
          onDone={() => finished(contact.name)} />
      )}
    </div>
  )
}

function ContactDialog({ row, segment, template, onClose, onDone }) {
  const [tab, setTab] = useState('log')
  const { data: history } = useLoad(() => crmApi.contacts(row.patientId), [row.patientId])
  const [channel, setChannel] = useState('CALL')
  const [outcome, setOutcome] = useState(null)
  const [note, setNote] = useState('')
  const [nextOn, setNextOn] = useState('')
  const [text, setText] = useState(template.replaceAll('{name}', row.name))
  const [booking, setBooking] = useState(false)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const { data: doctors } = useLoad(() => doctorApi.list({ size: 100 }), [], 'rec:doctors')

  const run = async (fn) => {
    setBusy(true)
    setError(null)
    try {
      await fn()
      onDone()
    } catch (e) {
      setError(e.message)
      setBusy(false)
    }
  }
  const save = (result = outcome) => run(() => crmApi.log({
    patientId: row.patientId, channel, outcome: result, reason: segment,
    note: note.trim() || null, nextContactOn: nextOn || null,
  }))
  const needsDate = outcome === 'LATER'

  if (booking) {
    // Shu yerning o'zida qabulga yozish: yozilgach natija avtomatik "Qabulga yozildi"
    return doctors ? (
      <NewAppointmentDialog doctors={doctors.content ?? []}
        initialPatient={{ id: row.patientId, fullName: row.name, phone: row.phone }}
        onClose={() => setBooking(false)}
        onDone={(a) => {
          setBooking(false)
          run(() => crmApi.log({ patientId: row.patientId, channel, outcome: 'BOOKED', reason: segment,
            note: t("Qabul: {0}", { 0: formatDateTime(a.startAt) }), nextContactOn: null }))
        }} />
    ) : <Modal title={row.name} onClose={() => setBooking(false)}><Loading /></Modal>
  }

  return (
    <Modal title={row.name} onClose={onClose}>
      <div className="stack">
        <p className="muted small">
          {row.detail}
          {row.phone && <> · <a href={`tel:${row.phone.replace(/\s/g, '')}`}>{row.phone}</a></>}
        </p>
        <div className="tabs" role="tablist">
          <button type="button" role="tab" aria-selected={tab === 'log'} className={`tab${tab === 'log' ? ' is-active' : ''}`} onClick={() => setTab('log')}>{t("Qo'ng'iroq natijasi")}</button>
          <button type="button" role="tab" aria-selected={tab === 'msg'} className={`tab${tab === 'msg' ? ' is-active' : ''}`} onClick={() => setTab('msg')}>{t("Telegram xabar")}</button>
        </div>
        <Alert>{error}</Alert>
        {tab === 'log' ? (
          <form className="stack" onSubmit={(e) => { e.preventDefault(); save() }}>
            <fieldset className="choice-row">
              <legend className="field-label">{t("Natija")}</legend>
              {RESULTS.map((k) => (
                <button key={k} type="button" aria-pressed={outcome === k}
                  className={`btn btn-sm ${outcome === k ? 'btn-primary' : 'btn-ghost'}`}
                  onClick={() => (k === 'BOOKED' ? setBooking(true) : setOutcome(k))}>
                  {OUTCOME[k]}
                </button>
              ))}
            </fieldset>
            {outcome && (
              <>
                <p className="muted small">
                  {outcome === 'NO_ANSWER'
                    ? t("Bemor ro'yxatda qoladi — keyinroq yana qo'ng'iroq qiling.")
                    : outcome === 'LATER'
                      ? t("Bemor shu kungacha ro'yxatdan yashiriladi, keyin yana chiqadi.")
                      : t("Bemor bu ro'yxatdan chiqadi.")}
                </p>
                <div className="grid-2">
                  <Field label={t("Qanday bog'lanildi")} name="channel" as="select" value={channel} onChange={(e) => setChannel(e.target.value)}>
                    {['CALL', 'TELEGRAM', 'VISIT'].map((k) => <option key={k} value={k}>{CHANNEL[k]}</option>)}
                  </Field>
                  <Field label={needsDate ? t("Qachon qayta bog'lanish") : t("Qachon qayta bog'lanish (ixtiyoriy)")} name="nextContactOn" type="date"
                    min={toISODate(new Date(Date.now() + 86400000))} value={nextOn} required={needsDate} onChange={(e) => setNextOn(e.target.value)} />
                </div>
                <Field label={t("Izoh (ixtiyoriy)")} name="note" as="textarea" rows={2} maxLength={500} value={note} onChange={(e) => setNote(e.target.value)} />
                <div><button type="submit" className="btn btn-primary" disabled={busy || (needsDate && !nextOn)}>{t("Saqlash")}</button></div>
              </>
            )}
          </form>
        ) : (
          <form className="stack" onSubmit={(e) => { e.preventDefault(); run(() => crmApi.message({ patientId: row.patientId, text: text.trim(), reason: segment })) }}>
            {!row.telegram && <Alert tone="info">{t("Bemor Telegramni ulamagan: xabar yuborib bo'lmaydi. Qo'ng'iroq qiling.")}</Alert>}
            <Field label={t("Xabar matni")} name="text" as="textarea" rows={4} maxLength={1000} value={text} onChange={(e) => setText(e.target.value)} />
            <p className="muted small">{t("Xabar yuborilgach bemor bu ro'yxatdan chiqadi.")}</p>
            <div><button type="submit" className="btn btn-primary" disabled={busy || !row.telegram || !text.trim()}>{t("Yuborish")}</button></div>
          </form>
        )}
        {history?.length > 0 && (
          <div>
            <h3 className="h4">{t("Oldingi aloqalar")}</h3>
            <ul className="plain-list">
              {history.map((h) => (
                <li key={h.id} className="plain-row">
                  <span className="grow small">
                    {formatDateTime(h.createdAt)} · {h.byName} · {CHANNEL[h.channel] ?? h.channel} · {OUTCOME[h.outcome] ?? h.outcome}
                    {h.reason && SEGMENTS[h.reason] && ` (${SEGMENTS[h.reason].title})`}
                    {h.nextContactOn && ` · ${t("qayta: {0}", { 0: formatDate(h.nextContactOn) })}`}
                    {h.note && ` · ${h.note}`}
                  </span>
                </li>
              ))}
            </ul>
          </div>
        )}
      </div>
    </Modal>
  )
}
