import { createContext, useContext, useState, useCallback, type ReactNode } from 'react'
import axios from 'axios'

interface AuthState {
  token: string | null
  userId: string | null
  email: string | null
}

interface AuthContextValue extends AuthState {
  login: (email: string, password: string) => Promise<void>
  register: (email: string, password: string) => Promise<void>
  logout: () => void
  isAuthenticated: boolean
}

const AuthContext = createContext<AuthContextValue | null>(null)

const TOKEN_KEY = 'payments_jwt'

export function AuthProvider({ children }: { children: ReactNode }) {
  const [state, setState] = useState<AuthState>(() => {
    const token = localStorage.getItem(TOKEN_KEY)
    return { token, userId: null, email: null }
  })

  const setAuth = useCallback((token: string, userId: string, email: string) => {
    localStorage.setItem(TOKEN_KEY, token)
    setState({ token, userId, email })
  }, [])

  const login = useCallback(async (email: string, password: string) => {
    const { data } = await axios.post('/auth/login', { email, password })
    setAuth(data.token, data.userId, data.email)
  }, [setAuth])

  const register = useCallback(async (email: string, password: string) => {
    const { data } = await axios.post('/auth/register', { email, password })
    setAuth(data.token, data.userId, data.email)
  }, [setAuth])

  const logout = useCallback(() => {
    localStorage.removeItem(TOKEN_KEY)
    setState({ token: null, userId: null, email: null })
  }, [])

  return (
    <AuthContext.Provider value={{ ...state, login, register, logout, isAuthenticated: !!state.token }}>
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used within AuthProvider')
  return ctx
}
