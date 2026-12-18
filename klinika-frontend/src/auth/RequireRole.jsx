import { Link, Navigate, useLocation } from 'react-router-dom'
import { t } from '../i18n/index.js'
import { can, useAuth } from './AuthContext.jsx'
import { homeFor } from '../utils/format.js'
import Loading from '../components/Loading.jsx'

/**
 * Sahifani faqat ko'rsatilgan rollarga ochadi. roles berilmasa, istalgan kirgan foydalanuvchiga.
 * perm: rol mos kelmasa ham, shu ruxsati bor xodim kira oladi (masalan, hisobotni ko'radigan registrator).
 * need: rol mos kelsa ham, shu ruxsat bo'lishi shart (masalan, kassasiz registrator kassaga kirmaydi).
 */
export default function RequireRole({ roles, perm, need, children }) {
  const { user, ready } = useAuth()
  const location = useLocation()

  if (!ready) return <Loading />
  if (!user) return <Navigate to="/login" replace state={{ from: location }} />
  const roleOk = !roles || roles.includes(user.role) || (perm && can(user, perm))
  if (!roleOk || (need && !can(user, need))) {
    const home = homeFor(user.role)
    // Bosh sahifaning o'ziga ruxsat yo'q bo'lsa (masalan, admin kassirdan "Kassa" ruxsatini olgan),
    // o'ziga yo'naltirish cheksiz aylanib, bo'sh sahifa chiqarardi: buning o'rniga tushuntiramiz
    if (home === location.pathname) return <NoAccess />
    return <Navigate to={home} replace />
  }
  return children
}

function NoAccess() {
  return (
    <div className="container page">
      <h1>{t("Bu bo'limga ruxsat yo'q")}</h1>
      <p className="muted measure">
        {t("Akkauntingizga hozircha ish bo'limi biriktirilmagan. Administratorga murojaat qiling: u \"Akkauntlar\" sahifasida kerakli ruxsatni beradi.")}
      </p>
      <Link to="/profile" className="btn btn-ghost">{t("Profil")}</Link>
    </div>
  )
}
