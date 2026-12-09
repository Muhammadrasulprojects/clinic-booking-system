import { useState } from 'react'
import { labApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useLive } from '../../hooks/useLive.js'
import Modal from '../../components/Modal.jsx'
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
  // Shifokor yangi tahlil buyursa, navbat o'zi yangilanadi
  useLive('lab', () => {
    queue.reload()
    done.reload()
  })
  const current = tab === 'queue' ? queue : done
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
        </div>
        <input type="search" className="toolbar-search" aria-label={t("Qidirish (bemor, tahlil yoki raqam)")}
          placeholder={t("Bemor, tahlil yoki raqam")} value={q} onChange={(e) => setQ(e.target.value)} />
      </div>

      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
      <Alert onClose={() => setActionError(null)}>{actionError}</Alert>
      <Alert>{current.error?.message}</Alert>

      {current.loading && !current.data ? <Loading /> : list.length === 0 ? (
        <EmptyState title={needle ? t("Hech narsa topilmadi") : tab === 'queue' ? t("Navbatda buyurtmalar yo'q") : t("Bajarilgan buyurtmalar yo'q")} />
      ) : (
        <ul className="appt-list">
          {list.map((o) => {
            const st = ORDER_STATUS[o.status]
            return (
              <li key={o.id} className="appt">
                <div className="appt-time">
                  <span className="appt-hour">#{o.id}</span>
                  <span className="appt-date">{formatDateTime(tab === 'done' && o.doneAt ? o.doneAt : o.createdAt)}</span>
                </div>
                <div className="appt-main">
                  <PatientLink patientId={o.patientId} memberId={o.familyMemberId}>{o.patientName}</PatientLink>
                  <span>{o.title}</span>
                  {o.note && <span className="muted small">{t("Izoh: {0}", { 0: o.note })}</span>}
                  <span className="muted small">{t("Shifokor: {0}", { 0: o.doctorName })}</span>
                </div>
                <span className="appt-badges"><span className={`badge badge-${st.tone}`}>{st.label}</span></span>
                {tab === 'queue' ? (
                  <div className="appt-actions">
                    <button type="button" className="btn btn-primary btn-sm" onClick={() => begin(o, setValuesFor)}>{t("Natija kiritish")}</button>
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => begin(o, setTarget)}>{t("Fayl biriktirish")}</button>
                  </div>
                ) : (
                  <div className="appt-actions">
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => setValuesFor({ ...o, readOnly: !canFix(o) })}>
                      {canFix(o) ? t("Ko'rish / tuzatish") : t("Ko'rish")}
                    </button>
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

      {target && (
        <Modal title={t("Natija: {0}", { 0: target.patientName })} onClose={close}>
          <div className="stack">
            <p className="muted">
              {t("{0}. Fayl (PDF yoki rasm) bemorning tibbiy kartasiga qo'shiladi, shifokor ham ko'radi.", { 0: target.title })}
            </p>
            <label className="checkbox">
              <input type="checkbox" checked={finish} onChange={(e) => setFinish(e.target.checked)} />
              {t("Bu buyurtmaning oxirgi fayli: yuklagach buyurtma yopiladi va bemorga xabar ketadi")}
            </label>
            <LabUploadForm
              upload={(title, file) => labApi.uploadResult(target.id, title, file, finish)}
              onDone={() => {
                setNotice(finish ? t("{0}: natija yuklandi, bemorga xabar yuborildi", { 0: target.patientName }) : t("{0}: fayl yuklandi, buyurtma ochiq", { 0: target.patientName }))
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
