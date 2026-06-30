import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import type { ReactNode } from 'react'
import { api, setUnauthorizedHandler, tokenStore } from './api'
import type { Principal } from './types'

/** Decodes a JWT payload (base64url) without verifying the signature. */
function decodePrincipal(token: string): Principal | null {
  try {
    const payload = token.split('.')[1]
    const json = atob(payload.replace(/-/g, '+').replace(/_/g, '/'))
    const claims = JSON.parse(json)
    return {
      userId: Number(claims.sub),
      login: claims.login,
      role: claims.role,
      exp: claims.exp,
    }
  } catch {
    return null
  }
}

function isExpired(principal: Principal | null): boolean {
  return !principal || principal.exp * 1000 <= Date.now()
}

interface AuthState {
  principal: Principal | null
  error: string | null
  login: (login: string, password: string) => Promise<void>
  logout: () => void
}

const AuthContext = createContext<AuthState | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [principal, setPrincipal] = useState<Principal | null>(() => {
    const token = tokenStore.get()
    return token ? decodePrincipal(token) : null
  })
  const [error, setError] = useState<string | null>(null)

  const logout = useCallback(() => {
    tokenStore.clear()
    setPrincipal(null)
  }, [])

  // Any 401 from the API forces a logout.
  useEffect(() => {
    setUnauthorizedHandler(logout)
  }, [logout])

  // Drop an expired token on mount.
  useEffect(() => {
    if (principal && isExpired(principal)) logout()
  }, [principal, logout])

  const login = useCallback(async (loginName: string, password: string) => {
    setError(null)
    const { token } = await api.login(loginName, password)
    const decoded = decodePrincipal(token)
    if (!decoded) {
      setError('Не удалось разобрать токен')
      return
    }
    // Both ADMIN and USER may sign in; the UI shows role-appropriate sections.
    tokenStore.set(token)
    setPrincipal(decoded)
  }, [])

  const value = useMemo<AuthState>(
    () => ({ principal, error, login, logout }),
    [principal, error, login, logout],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used within AuthProvider')
  return ctx
}
