import { useState } from 'react'
import { labApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useLive } from '../../hooks/useLive.js'
import Modal from '../../components/Modal.jsx'
import Field from '../../components/Field.jsx'
import PatientLink from '../../components/PatientLink.jsx'
import LabUploadForm from '../../components/LabUploadForm.jsx'
import ValuesDialog from './ValuesDialog.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import { ORDER_STATUS, formatDateTime, parseLocal } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

const FIX_HOURS = 24

/**
 * Laborant: shifokorlar buyurgan tahlillar navbati (eskisi tepada). Ish tartibi oddiy:
 * "Natija kiritish" (qiymatlar jadvali) yoki "Fayl biriktirish" — saqlangach bemor va shifokorga xabar ketadi.
 * Xato kiritilgan natijani 24 soat ichida "Bajarilganlar"dan tuzatish mumkin.
 */
export default function LabPage() {
  const [tab, setTab] = useState('queue')
  const [target, setTarget] = useState(null)
  const [valuesFor, setValuesFor] = useState(null)
  const [finish, setFinish] = useState(true)
  const [notice, setNotice] = useState(null)
  const [actionError, setActionError] = useState(null)
  const [q, setQ] = useState('')
  const queue = useLoad(() => labApi.queue(), [], 'lab:queue')
  const done = useLoad(() => labApi.done(), [], 'lab:done')
  const cancelled = useLoad(() => labApi.cancelled(), [], 'lab:cancelled')
  const [cancelling, setCancelling] = useState(null) // { order, reason }
  // Shifokor yangi tahlil buyursa, navbat o'zi yangilanadi
  useLive('lab', () => {
    queue.reload()
    done.reload()
    cancelled.reload()
  })
  const current = tab === 'queue' ? queue : tab === 'done' ? done : cancelled
  const needle = q.trim().toLowerCase()
  const list = (current.data ?? []).filter((o) => !needle
    || [o.patientName, o.title, o.doctorName, `#${o.id}`].some((x) => x?.toLowerCase().includes(needle)))
  const canFix = (o) => o.doneAt && parseLocal(o.doneAt).getTime() + FIX_HOURS * 3600000 > Date.now()

  // Laborant ishni boshladi: buyurtma "jarayonda" bo'ladi (alohida tugma kerak emas)
  const begin = (order, open) => {
    setActionError(null)
    open(order)
    if (order.status === 'ORDERED') labApi.start(order.id).then(() => queue.reload()).catch(() => {})
  }

  const close = () => {
    setTarget(null)
    setFinish(true)
  }

  return (
    <div className="container page">
      <div className="page-head">
        <h1>{t("Tahlillar")}</h1>
        {queue.data && <p className="muted">{t("{0} ta buyurtma kutmoqda", { 0: queue.data.length })}</p>}
      </div>
      <div className="toolbar">
        <div className="tabs" role="tablist">
          <button type="button" role="tab" aria-selected={tab === 'queue'} className={`tab${tab === 'queue' ? ' is-active' : ''}`}
            onClick={() => setTab('queue')}>
            {t("Navbat")}{queue.data?.length > 0 && <span className="tab-count">{queue.data.length}</span>}
          </button>
          <button type="button" role="tab" aria-selected={tab === 'done'} className={`tab${tab === 'done' ? ' is-active' : ''}`}
            onClick={() => setTab('done')}>{t("Bajarilganlar")}</button>
          <button type="button" role="tab" aria-selected={tab === 'cancelled'} className={`tab${tab === 'cancelled' ? ' is-active' : ''}`}
            onClick={() => setTab('cancelled')}>{t("Bekor qilinganlar")}</button>
        </div>
        <input type="search" className="toolbar-search" aria-label={t("Qidirish (bemor, tahlil yoki raqam)")}
          placeholder={t("Bemor, tahlil yoki raqam")} value={q} onChange={(e) => setQ(e.target.value)} />
      </div>

      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
      <Alert onClose={() => setActionError(null)}>{actionError}</Alert>
      <Alert>{current.error?.message}</Alert>

      {current.loading && !current.data ? <Loading /> : list.length === 0 ? (
        <EmptyState title={needle ? t("Hech narsa topilmadi") : tab === 'queue' ? t("Navbatda buyurtmalar yo'q")
          : tab === 'done' ? t("Bajarilgan buyurtmalar yo'q") : t("Bekor qilingan buyurtmalar yo'q")} />
      ) : (
        <ul className="appt-list">
          {list.map((o) => {
            const st = ORDER_STATUS[o.status]
            return (
              <li key={o.id} className="appt">
                <div className="appt-time">
                  <span className="appt-hour">#{o.id}</span>
                  <span className="appt-date">{formatDateTime(tab === 'done' && o.doneAt ? o.doneAt : tab === 'cancelled' && o.cancelledAt ? o.cancelledAt : o.createdAt)}</span>
                </div>
                <div className="appt-main">
                  <PatientLink patientId={o.patientId} memberId={o.familyMemberId}>{o.patientName}</PatientLink>
                  <span>{o.title}</span>
                  {o.note && <span className="muted small">{t("Izoh: {0}", { 0: o.note })}</span>}
                  <span className="muted small">{t("Shifokor: {0}", { 0: o.doctorName })}</span>
                  {o.cancelReason && <span className="small order-cancel-reason">{t("Bekor qilish sababi: {0}", { 0: o.cancelReason })}</span>}
                </div>
                <span className="appt-badges"><span className={`badge badge-${st.tone}`}>{st.label}</span></span>
                {tab === 'queue' ? (
                  <div className="appt-actions">
                    <button type="button" className="btn btn-primary btn-sm" onClick={() => begin(o, setValuesFor)}>{t("Natija kiritish")}</button>
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => begin(o, setTarget)}>{t("Fayl biriktirish")}</button>
                    <button type="button" className="btn btn-ghost btn-sm btn-ghost-danger" onClick={() => { setActionError(null); setCancelling({ order: o, reason: '' }) }}>
                      {t("Bekor qilish")}
                    </button>
                  </div>
                ) : tab === 'cancelled' ? null : (
                  <div className="appt-actions">
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => setValuesFor({ ...o, readOnly: !canFix(o) })}>
                      {canFix(o) ? t("Ko'rish / tuzatish") : t("Ko'rish")}
                    </button>
                    {canFix(o) && (
                      <button type="button" className="btn btn-ghost btn-sm" onClick={() => { setActionError(null); setTarget(o) }}>
                        {t("Fayl qo'shish")}
                      </button>
                    )}
                  </div>
                )}
              </li>
            )
          })}
        </ul>
      )}

      {valuesFor && (
        <ValuesDialog order={valuesFor} onClose={() => setValuesFor(null)}
          onDone={(finished) => {
            setNotice(valuesFor.status === 'DONE'
              ? t("{0}: natija tuzatildi", { 0: valuesFor.patientName })
              : finished ? t("{0}: natijalar saqlandi, bemorga xabar yuborildi", { 0: valuesFor.patientName }) : t("{0}: natijalar saqlandi, buyurtma ochiq", { 0: valuesFor.patientName }))
            setValuesFor(null)
            queue.reload()
            done.reload()
          }} />
      )}

      {cancelling && (
        <CancelDialog state={cancelling} onChange={setCancelling} onClose={() => setCancelling(null)}
          onDone={(o) => {
            setNotice(t("{0}: buyurtma bekor qilindi, bemorga xabar yuborildi", { 0: o.patientName }))
            setCancelling(null)
            queue.reload()
            cancelled.reload()
          }} />
      )}

      {target && (
        <Modal title={t("Natija: {0}", { 0: target.patientName })} onClose={close}>
          <div className="stack">
            <p className="muted">
              {t("{0}. Fayl (PDF yoki rasm) bemorning tibbiy kartasiga qo'shiladi, shifokor ham ko'radi.", { 0: target.title })}
            </p>
            {target.status === 'DONE' ? (
              <p className="muted small">{t("Buyurtma yopilgan: fayl qo'shiladi, bemorga qayta xabar yuborilmaydi (24 soat ichida).")}</p>
            ) : (
              <label className="checkbox">
                <input type="checkbox" checked={finish} onChange={(e) => setFinish(e.target.checked)} />
                {t("Fayllar yuklangach buyurtma yopilsin va bemorga xabar ketsin")}
              </label>
            )}
            <LabUploadForm
              defaultTitle={target.title}
              upload={(title, file, last) => labApi.uploadResult(target.id, title, file, finish && last)}
              onDone={() => {
                setNotice(target.status === 'DONE' ? t("{0}: fayl qo'shildi", { 0: target.patientName })
                  : finish ? t("{0}: natija yuklandi, bemorga xabar yuborildi", { 0: target.patientName }) : t("{0}: fayl yuklandi, buyurtma ochiq", { 0: target.patientName }))
                close()
                queue.reload()
                done.reload()
              }}
            />
          </div>
        </Modal>
      )}
    </div>
  )
}

const REASONS = [
  () => t("Namuna yaroqsiz (gemoliz, laxta)"),
  () => t("Bemor kelmadi"),
  () => t("Takroriy buyurtma"),
  () => t("Shifokor so'rovi bilan"),
  () => t("Reagent yoki uskuna yo'q"),
]

/** 16.11: laborant buyurtmani bekor qiladi — sabab majburiy (tayyor variantlar yoki o'z matni), tasdiqlash bilan. */
function CancelDialog({ state, onChange, onClose, onDone }) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const { order, reason } = state
  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await labApi.cancel(order.id, reason.trim())
      onDone(order)
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }
  return (
    <Modal title={t("Buyurtmani bekor qilish")} onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <div className="lab-cancel-summary">
          <strong>#{order.id} · {order.title}</strong>
          <span className="muted small">{order.patientName} · {t("Shifokor: {0}", { 0: order.doctorName })}</span>
        </div>
        <Alert>{error}</Alert>
        <div className="chip-row" role="group" aria-label={t("Tayyor sabablar")}>
          {REASONS.map((r) => {
            const text = r()
            return (
              <button key={text} type="button" className={`chip${reason === text ? ' is-active' : ''}`}
                aria-pressed={reason === text} onClick={() => onChange({ ...state, reason: text })}>{text}</button>
            )
          })}
        </div>
        <Field label={t("Sabab")} name="cancelReason" as="textarea" rows={3} maxLength={300} required minLength={3} value={reason}
          placeholder={t("Bemor va shifokor shu sababni ko'radi")}
          onChange={(e) => onChange({ ...state, reason: e.target.value })} />
        <p className="muted small">{t("Bekor qilingach, buyurtma navbatdan chiqadi. Bemorga sababi bilan xabar boradi, shifokor ham ko'radi. Amal jurnalga yoziladi.")}</p>
        <div className="row-actions">
          <button type="submit" className="btn btn-danger" disabled={busy || reason.trim().length < 3}>
            {busy ? t("Saqlanmoqda") : t("Bekor qilish")}
          </button>
          <button type="button" className="btn btn-ghost" onClick={onClose}>{t("Yopish")}</button>
        </div>
      </form>
    </Modal>
  )
}
