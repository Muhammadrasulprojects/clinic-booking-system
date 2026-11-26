import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext.jsx'
import { securityApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Alert from '../../components/Alert.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import { formatDateTime } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/** Faol seanslar: qaysi qurilmalarda kirilgan, bittasini yoki boshqa hammasini chiqarish. */

export function SessionsList({ onNotice }) {
  const { clear } = useAuth()
  const navigate = useNavigate()
  const { data, error, reload } = useLoad(() => securityApi.sessions(), [])
  const [confirmAll, setConfirmAll] = useState(false)
  const [actionError, setActionError] = useState(null)

  const revoke = async (s) => {
    setActionError(null)
    try {
      await securityApi.revokeSession(s.id)
      onNotice(t("{0}: qurilma chiqarildi", { 0: s.device ?? t("Noma'lum qurilma") }))
      reload()
    } catch (err) {
      setActionError(err.message)
    }
  }

  return (
    <div className="stack">
      <div className="security-row">
        <div>
          <strong>{t('Faol seanslar')}</strong>
          <p className="muted small">{t("Tanimagan qurilmani ko'rsangiz, uni chiqaring va parolni almashtiring.")}</p>
        </div>
        <button type="button" className="btn btn-ghost btn-sm" onClick={() => setConfirmAll(true)}>
          {t('Barcha qurilmalardan chiqish')}
        </button>
      </div>
      <Alert>{error?.message || actionError}</Alert>
      <ul className="session-list">
        {(data ?? []).map((s) => (
          <li key={s.id}>
            <div>
              <strong>{s.device ?? t("Noma'lum qurilma")}</strong>
              {s.current && <span className="badge badge-confirmed">{t('Shu qurilma')}</span>}
              <div className="muted small">
                {t('Oxirgi faollik: {0}', { 0: formatDateTime(s.lastUsedAt) })}
                {s.ip && ` · IP ${s.ip}`}
              </div>
            </div>
            {!s.current && (
              <button type="button" className="btn btn-ghost btn-sm" onClick={() => revoke(s)}>{t('Chiqarish')}</button>
            )}
          </li>
        ))}
      </ul>
      {confirmAll && (
        <ConfirmDialog
          title={t('Barcha qurilmalardan chiqish')}
          confirmText={t('Chiqish')}
          danger
          onClose={() => setConfirmAll(false)}
          onConfirm={async () => {
            await securityApi.logoutAll()
            clear()
            navigate('/login', { replace: true })
          }}
        >
          {t("Hisobingiz barcha qurilmalarda, shu jumladan shu brauzerda yopiladi. Keyin qaytadan kirasiz.")}
        </ConfirmDialog>
      )}
    </div>
  )
}
