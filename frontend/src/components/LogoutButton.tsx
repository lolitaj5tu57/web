import { useNavigate } from 'react-router-dom'
import { useAuth } from '../context/useAuth'
import { LogoutIcon } from './Icons'

export function LogoutButton() {
  const { logout } = useAuth()
  const navigate = useNavigate()

  return (
    <button
      type="button"
      className="btn btn-ghost"
      aria-label="Log out"
      onClick={() => {
        logout()
        navigate('/login', { replace: true })
      }}
    >
      <LogoutIcon size={18} />
      <span>Log out</span>
    </button>
  )
}
