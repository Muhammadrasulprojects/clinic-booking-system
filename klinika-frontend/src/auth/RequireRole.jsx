import { Navigate, useLocation } from 'react-router-dom'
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
  if (!roleOk || (need && !can(user, need))) return <Navigate to={homeFor(user.role)} replace />
  return children
}
