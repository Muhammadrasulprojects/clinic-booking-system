import { useState } from 'react'
import { doctorPanelApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useLive } from '../../hooks/useLive.js'
import Alert from '../../components/Alert.jsx'
import { formatDateTime, formatRange } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

export const REQUEST_STATUS = {
  PENDING: { label: t("Ko'rib chiqilmoqda"), tone: 'pending' },
  APPROVED: { label: t("Tasdiqlandi"), tone: 'done' },
  REJECTED: { label: t("Rad etildi"), tone: 'danger' },
  CANCELLED: { label: t("Bekor qilindi"), tone: 'muted' },
}

export function requestTitle(r) {
  return r.type === 'SCHEDULE' ? t("Ish jadvalini o'zgartirish") : t("Ta'til: {0}", { 0: formatRange(r.startDate, r.endDate) })
}

/** Shifokorning o'z so'rovlari: holati, administrator izohi, kutilayotganini bekor qilish. */
export default function MyRequests({ refreshKey }) {
  const { data, error, reload } = useLoad(() => doctorPanelApi.requests(), [refreshKey])
  useLive('requests', reload)
  const [message, setMessage] = useState(null)

  const cancel = async (id) => {
    try {
      await doctorPanelApi.cancelRequest(id)
      reload()
    } catch (e) {
      setMessage(e.message)
    }
  }

  return (
    <section className="panel">
      <h2 className="h3">{t("Mening so'rovlarim")}</h2>
      <Alert>{error?.message || message}</Alert>
      {data?.length === 0 && <p className="muted">{t("Hali so'rov yubormagansiz.")}</p>}
      <ul className="plain-list">
        {data?.map((r) => {
          const st = REQUEST_STATUS[r.status]
          return (
            <li key={r.id} className="plain-row request-row">
              <span className="grow">
                <strong>{requestTitle(r)}</strong>
                {r.reason && <span className="muted">, {r.reason}</span>}
                <br />
                <span className="muted small">
                  {formatDateTime(r.createdAt)}
                  {r.decisionNote && t(" · Administrator: {0}", { 0: r.decisionNote })}
                </span>
              </span>
              <span className={`badge badge-${st.tone}`}>{st.label}</span>
              {r.status === 'PENDING' && (
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => cancel(r.id)}>
                  {t("Bekor qilish")}
                </button>
              )}
            </li>
          )
        })}
      </ul>
    </section>
  )
}
