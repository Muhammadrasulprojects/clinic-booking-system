import { useState } from 'react'
import { labApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useLive } from '../../hooks/useLive.js'
import Modal from '../../components/Modal.jsx'
import LabUploadForm from '../../components/LabUploadForm.jsx'
import ValuesDialog from './ValuesDialog.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import { ORDER_STATUS, formatDateTime } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/** Laborant: shifokorlar buyurgan tahlillar navbati. Natija faylini yuklaydi, bemorga xabar ketadi. */
export default function LabPage() {
  const [tab, setTab] = useState('queue')
  const [target, setTarget] = useState(null)
  const [valuesFor, setValuesFor] = useState(null)
  const [finish, setFinish] = useState(true)
  const [notice, setNotice] = useState(null)
  const [actionError, setActionError] = useState(null)
  const queue = useLoad(() => labApi.queue(), [], 'lab:queue')
  const done = useLoad(() => labApi.done(), [], 'lab:done')
  // Shifokor yangi tahlil buyursa, navbat o'zi yangilanadi
  useLive('lab', () => {
    queue.reload()
    done.reload()
  })
  const current = tab === 'queue' ? queue : done

  const start = async (order) => {
    setActionError(null)
    try {
      await labApi.start(order.id)
      queue.reload()
    } catch (err) {
      setActionError(err.message)
    }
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
      <div className="tabs" role="tablist">
        <button type="button" role="tab" aria-selected={tab === 'queue'} className={`tab${tab === 'queue' ? ' is-active' : ''}`}
          onClick={() => setTab('queue')}>{t("Navbat")}</button>
        <button type="button" role="tab" aria-selected={tab === 'done'} className={`tab${tab === 'done' ? ' is-active' : ''}`}
          onClick={() => setTab('done')}>{t("Bajarilganlar")}</button>
      </div>

      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
      <Alert onClose={() => setActionError(null)}>{actionError}</Alert>
      <Alert>{current.error?.message}</Alert>

      {current.loading && !current.data ? <Loading /> : current.data?.length === 0 ? (
        <EmptyState title={tab === 'queue' ? t("Navbatda buyurtmalar yo'q") : t("Bajarilgan buyurtmalar yo'q")} />
      ) : (
        <ul className="appt-list">
          {current.data?.map((o) => {
            const st = ORDER_STATUS[o.status]
            return (
              <li key={o.id} className="appt">
                <div className="appt-time">
                  <span className="appt-hour">#{o.id}</span>
                  <span className="appt-date">{formatDateTime(o.createdAt)}</span>
                </div>
                <div className="appt-main">
                  <span className="appt-title">{o.patientName}</span>
                  <span>{o.title}</span>
                  {o.note && <span className="muted small">{t("Izoh: {0}", { 0: o.note })}</span>}
                  <span className="muted small">{t("Shifokor: {0}", { 0: o.doctorName })}</span>
                </div>
                <span className="appt-badges"><span className={`badge badge-${st.tone}`}>{st.label}</span></span>
                {tab === 'queue' && (
                  <div className="appt-actions">
                    {o.status === 'ORDERED' && (
                      <button type="button" className="btn btn-ghost btn-sm" onClick={() => start(o)}>{t("Boshlash")}</button>
                    )}
                    <button type="button" className="btn btn-primary btn-sm" onClick={() => setValuesFor(o)}>{t("Jadval kiritish")}</button>
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => setTarget(o)}>{t("Fayl yuklash")}</button>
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
            setNotice(finished ? t("{0}: natijalar saqlandi, bemorga xabar yuborildi", { 0: valuesFor.patientName }) : t("{0}: natijalar saqlandi, buyurtma ochiq", { 0: valuesFor.patientName }))
            setValuesFor(null)
            queue.reload()
            done.reload()
          }} />
      )}

      {target && (
        <Modal title={t("Natija: {0}", { 0: target.patientName })} onClose={close}>
          <div className="stack">
            <p className="muted">
              {t("{0}. Fayl bemorning tibbiy kartasiga qo'shiladi, shifokor ham ko'radi. Yuklangan faylni keyin ochib ko'rib bo'lmaydi.", { 0: target.title })}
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
