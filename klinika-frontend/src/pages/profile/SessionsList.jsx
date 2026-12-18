import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext.jsx'
import { securityApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Alert from '../../components/Alert.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import { formatDateTime } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/**
 * Faol seanslar (16.10): har bir qurilma alohida — bittasini, belgilanganlarini, shu qurilmadan boshqa
 * hammasini yoki hammasini (shu brauzer bilan) chiqarish mumkin.
 */
export function SessionsList({ onNotice }) {
  const { clear, logout } = useAuth()
  const navigate = useNavigate()
  const { data, error, reload } = useLoad(() => securityApi.sessions(), [])
  const [selected, setSelected] = useState([])
  const [confirm, setConfirm] = useState(null) // 'all' | 'others' | 'selected' | session
  const [actionError, setActionError] = useState(null)

  const sessions = data ?? []
  const others = sessions.filter((s) => !s.current)
  const name = (s) => s.device ?? t("Noma'lum qurilma")

  const toggle = (id) => setSelected((list) => (list.includes(id) ? list.filter((x) => x !== id) : [...list, id]))

  /** Bir nechta qurilmani chiqaradi; shu qurilma ham bo'lsa, oxirida tizimdan chiqadi. */
  const revokeMany = async (list) => {
    setActionError(null)
    const mine = list.find((s) => s.current)
    try {
      for (const s of list.filter((x) => !x.current)) await securityApi.revokeSession(s.id)
      setSelected([])
      if (mine) {
        await logout()
        navigate('/login', { replace: true })
        return
      }
      onNotice(list.length === 1
        ? t('{0}: qurilma chiqarildi', { 0: name(list[0]) })
        : t('{0} ta qurilma chiqarildi', { 0: list.length }))
      reload()
    } catch (err) {
      setActionError(err.message)
      reload()
    }
  }

  const confirmText = () => {
    if (confirm === 'others') return t("Shu qurilmadan boshqa barcha qurilmalarda ({0} ta) hisobingiz yopiladi.", { 0: others.length })
    if (confirm === 'selected') {
      const list = sessions.filter((s) => selected.includes(s.id))
      return t("Tanlangan qurilmalardan chiqiladi: {0}.", { 0: list.map(name).join(', ') })
        + (list.some((s) => s.current) ? ` ${t('Shu qurilma ham tanlangan: keyin qaytadan kirasiz.')}` : '')
    }
    if (confirm === 'all') return t('Hisobingiz barcha qurilmalarda, shu jumladan shu brauzerda yopiladi. Keyin qaytadan kirasiz.')
    return confirm?.current
      ? t('Shu qurilmadan chiqasiz. Keyin qaytadan kirishingiz kerak bo\'ladi.')
      : t('{0} qurilmasida hisobingiz yopiladi.', { 0: name(confirm) })
  }

  const run = async () => {
    if (confirm === 'all') {
      await securityApi.logoutAll()
      clear()
      navigate('/login', { replace: true })
    } else if (confirm === 'others') {
      await revokeMany(others)
    } else if (confirm === 'selected') {
      await revokeMany(sessions.filter((s) => selected.includes(s.id)))
    } else {
      await revokeMany([confirm])
    }
  }

  return (
    <div className="stack">
      <div className="security-row">
        <div>
          <strong>{t('Faol seanslar')}</strong>
          <p className="muted small">
            {t("Hisobingiz kirilgan qurilmalar. Keraklisini belgilab chiqaring; tanimagan qurilmani ko'rsangiz, uni chiqaring va parolni almashtiring.")}
          </p>
        </div>
      </div>
      <Alert>{error?.message || actionError}</Alert>
      {sessions.length === 1 && (
        <p className="muted small">{t('Hozir hisobingizga faqat shu qurilmadan kirilgan.')}</p>
      )}
      <ul className="session-list">
        {sessions.map((s) => (
          <li key={s.id} className={selected.includes(s.id) ? 'is-selected' : ''}>
            <label className="session-pick">
              <input type="checkbox" checked={selected.includes(s.id)} onChange={() => toggle(s.id)}
                aria-label={t('{0} ni tanlash', { 0: name(s) })} />
              <span>
                <strong>{name(s)}</strong>
                {s.current && <span className="badge badge-confirmed">{t('Shu qurilma')}</span>}
                <span className="muted small session-meta">
                  {t('Oxirgi faollik: {0}', { 0: formatDateTime(s.lastUsedAt) })}
                  {s.createdAt && ` · ${t('Kirgan: {0}', { 0: formatDateTime(s.createdAt) })}`}
                  {s.ip && ` · IP ${s.ip}`}
                </span>
              </span>
            </label>
            <button type="button" className="btn btn-ghost btn-sm" onClick={() => setConfirm(s)}>
              {s.current ? t('Shu qurilmadan chiqish') : t('Chiqarish')}
            </button>
          </li>
        ))}
      </ul>
      <div className="row-actions">
        {selected.length > 0 && (
          <button type="button" className="btn btn-primary btn-sm" onClick={() => setConfirm('selected')}>
            {t('Tanlanganlardan chiqish ({0})', { 0: selected.length })}
          </button>
        )}
        {others.length > 0 && (
          <button type="button" className="btn btn-ghost btn-sm" onClick={() => setConfirm('others')}>
            {t('Boshqa barcha qurilmalardan chiqish')}
          </button>
        )}
        <button type="button" className="btn btn-ghost btn-sm text-danger" onClick={() => setConfirm('all')}>
          {t('Barcha qurilmalardan chiqish')}
        </button>
      </div>
      {confirm && (
        <ConfirmDialog
          title={confirm === 'all' ? t('Barcha qurilmalardan chiqish') : t('Qurilmadan chiqarish')}
          confirmText={t('Chiqish')}
          danger
          onClose={() => setConfirm(null)}
          onConfirm={run}
        >
          {confirmText()}
        </ConfirmDialog>
      )}
    </div>
  )
}
