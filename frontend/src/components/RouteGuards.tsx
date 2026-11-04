import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../context/useAuth'
import { Spinner } from './Spinner'

/** Only logged-in users. Others go to /login and come back after logging in. */
export function RequireAuth() {
  const { status } = useAuth()
  const location = useLocation()

  if (status === 'loading') return <Spinner fullPage />
  if (status === 'anonymous') {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />
  }
  return <Outlet />
}

/** Recommendations, requests and connecting need a complete profile (decisions 2.4). */
export function RequireCompleteProfile() {
  const { account } = useAuth()
  if (!account?.profileComplete) {
    return <Navigate to="/profile" replace state={{ needsProfile: true }} />
  }
  return <Outlet />
}

/** Login and register pages: a logged-in user has nothing to do there. */
export function RedirectIfAuthenticated() {
  const { status } = useAuth()
  if (status === 'loading') return <Spinner fullPage />
  if (status === 'authenticated') return <Navigate to="/" replace />
  return <Outlet />
}
