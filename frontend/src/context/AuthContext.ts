import { createContext } from 'react'
import type { Account, Credentials } from '../types/api'

export type AuthStatus = 'loading' | 'authenticated' | 'anonymous'

export interface AuthContextValue {
  status: AuthStatus
  /** Set when status is 'authenticated'. */
  account: Account | null
  login: (credentials: Credentials) => Promise<void>
  register: (credentials: Credentials) => Promise<void>
  logout: () => void
  /** Re-read /me/account, e.g. after saving the profile (profileComplete may change). */
  refreshAccount: () => Promise<void>
}

export const AuthContext = createContext<AuthContextValue | null>(null)
