import { Navigate, useLocation } from 'react-router-dom'
import { useAuth } from './AuthContext.jsx'
import { homeFor } from '../utils/format.js'
import Loading from '../components/Loading.jsx'

/** Sahifani faqat ko'rsatilgan rollarga ochadi. roles berilmasa, istalgan kirgan foydalanuvchiga. */
export default function RequireRole({ roles, children }) {
  const { user, ready } = useAuth()
  const location = useLocation()

  if (!ready) return <Loading />
  if (!user) return <Navigate to="/login" replace state={{ from: location }} />
  if (roles && !roles.includes(user.role)) return <Navigate to={homeFor(user.role)} replace />
  return children
}
