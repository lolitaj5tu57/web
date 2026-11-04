import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { onUnauthorized } from '../api/client'
import { authApi, meApi } from '../api/endpoints'
import { readToken, writeToken } from '../api/tokenStorage'
import type { Account, Credentials } from '../types/api'
import { AuthContext, type AuthContextValue, type AuthStatus } from './AuthContext'

export function AuthProvider({ children }: { children: ReactNode }) {
  const [status, setStatus] = useState<AuthStatus>(() => (readToken() ? 'loading' : 'anonymous'))
  const [account, setAccount] = useState<Account | null>(null)

  const logout = useCallback(() => {
    writeToken(null)
    setAccount(null)
    setStatus('anonymous')
  }, [])

  const loadAccount = useCallback(async () => {
    try {
      const acc = await meApi.account()
      setAccount(acc)
      setStatus('authenticated')
    } catch (error) {
      // A 401 already triggered logout through onUnauthorized.
      // Any other failure (server down) also ends the session cleanly.
      logout()
      throw error
    }
  }, [logout])

  // Any 401 on a logged-in request means the token is no longer valid.
  useEffect(() => {
    onUnauthorized(logout)
    return () => onUnauthorized(null)
  }, [logout])

  // Restore the session after a page refresh.
  useEffect(() => {
    if (!readToken()) return
    let cancelled = false
    meApi
      .account()
      .then((acc) => {
        if (cancelled) return
        setAccount(acc)
        setStatus('authenticated')
      })
      .catch(() => {
        if (!cancelled) logout()
      })
    return () => {
      cancelled = true
    }
  }, [logout])

  const startSession = useCallback(
    async (token: string) => {
      writeToken(token)
      await loadAccount()
    },
    [loadAccount],
  )

  const login = useCallback(
    async (credentials: Credentials) => {
      const { token } = await authApi.login(credentials)
      await startSession(token)
    },
    [startSession],
  )

  const register = useCallback(
    async (credentials: Credentials) => {
      const { token } = await authApi.register(credentials)
      await startSession(token)
    },
    [startSession],
  )

  const refreshAccount = useCallback(async () => {
    const acc = await meApi.account()
    setAccount(acc)
  }, [])

  const value = useMemo<AuthContextValue>(
    () => ({ status, account, login, register, logout, refreshAccount }),
    [status, account, login, register, logout, refreshAccount],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
