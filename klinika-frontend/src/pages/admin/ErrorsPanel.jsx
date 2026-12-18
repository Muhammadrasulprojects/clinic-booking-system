import { useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Alert from '../../components/Alert.jsx'
import Loading from '../../components/Loading.jsx'
import { formatDateTime } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/**
 * Xatolar jurnali (16.6): foydalanuvchi brauzerida sahifa buzilgan yoki serverda kutilmagan xato bo'lgan.
 * Bir xil xato bitta qatorda, necha marta takrorlangani bilan. "Tuzatildi" bosilgach ro'yxatdan chiqadi;
 * yana takrorlansa, qaytib keladi.
 */
export default function ErrorsPanel() {
  const { data, error, loading, reload } = useLoad(() => adminApi.errors(false), [], 'admin:errors')
  const [busy, setBusy] = useState(false)
  const [open, setOpen] = useState(null)
  const [actionError, setActionError] = useState(null)

  const run = async (fn) => {
    setBusy(true)
    setActionError(null)
    try {
      await fn()
      reload()
    } catch (err) {
      setActionError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="panel stack" aria-labelledby="errors-title">
      <div className="page-head">
        <h2 id="errors-title">{t("Xatolar")}</h2>
        {data?.length > 0 && (
          <button type="button" className="btn btn-ghost" disabled={busy} onClick={() => run(adminApi.resolveAllErrors)}>
            {t("Hammasini yopish")}
          </button>
        )}
      </div>
      <p className="muted measure">
        {t("Foydalanuvchida sahifa buzilsa yoki serverda kutilmagan xato bo'lsa, shu yerda paydo bo'ladi. Telegram ulangan bo'lsa, yangi server xatosi haqida darhol xabar keladi.")}
      </p>
      <Alert>{error?.message || actionError}</Alert>
      {loading && !data ? <Loading /> : data?.length === 0 ? (
        <Alert tone="success">{t("Ochiq xato yo'q.")}</Alert>
      ) : (
        <ul className="error-list">
          {(data ?? []).map((e) => (
            <li key={e.id} className="error-item">
              <div className="error-head">
                <span className={`badge ${e.source === 'SERVER' ? 'badge-cancelled' : 'badge-pending'}`}>
                  {e.source === 'SERVER' ? t("Server") : t("Brauzer")}
                </span>
                <strong className="error-message">{e.message}</strong>
              </div>
              <p className="muted small">
                {t("{0} marta · oxirgisi {1}", { 0: e.occurrences, 1: formatDateTime(e.lastSeen) })}
                {e.path && ` · ${e.path}`}
                {e.userName && ` · ${e.userName}`}
                {e.appVersion && ` · v${e.appVersion}`}
              </p>
              <div className="row-actions">
                {e.detail && (
                  <button type="button" className="btn btn-ghost btn-sm" aria-expanded={open === e.id}
                    onClick={() => setOpen(open === e.id ? null : e.id)}>
                    {open === e.id ? t("Yashirish") : t("Texnik ma'lumot")}
                  </button>
                )}
                <button type="button" className="btn btn-ghost btn-sm" disabled={busy} onClick={() => run(() => adminApi.resolveError(e.id))}>
                  {t("Tuzatildi")}
                </button>
              </div>
              {open === e.id && <pre className="code-block error-detail">{e.detail}</pre>}
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
