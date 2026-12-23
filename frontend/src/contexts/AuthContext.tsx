import { createContext, useContext, useState, useEffect, type ReactNode } from 'react'
import axios from 'axios'
import type { AuthUser } from '@/types/auth.types'
import { Role } from '@/types/enums'
import { queryClient } from '@/lib/queryClient'
import { authService } from '@/api/services/auth.service'

interface AuthContextType {
  user: AuthUser | null
  login: (user: AuthUser) => void
  logout: () => void
  isAuthenticated: boolean
  isLoading: boolean
}

const AuthContext = createContext<AuthContextType | null>(null)

function isTokenExpired(token: string): boolean {
  try {
    const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')))
    return payload.exp * 1000 < Date.now()
  } catch {
    return true
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(null)
  const [isLoading, setIsLoading] = useState(true)

  useEffect(() => {
    const init = async () => {
      const token = localStorage.getItem('accessToken')
      const username = localStorage.getItem('username')
      const role = localStorage.getItem('role') as Role | null
      const storedRefreshToken = localStorage.getItem('refreshToken')

      if (!token || !username || !role || !storedRefreshToken) {
        setIsLoading(false)
        return
      }

      if (!isTokenExpired(token)) {
        // Récupérer le rôle actuel depuis la DB (peut avoir changé depuis le dernier login)
        try {
          const profile = await authService.getProfile()
          const freshRole = profile.role as Role
          if (freshRole !== role) {
            localStorage.setItem('role', freshRole)
          }
          setUser({ accessToken: token, refreshToken: storedRefreshToken, username, role: freshRole })
        } catch {
          // Si l'appel échoue (réseau), on utilise le rôle stocké
          setUser({ accessToken: token, refreshToken: storedRefreshToken, username, role })
        }
        setIsLoading(false)
        return
      }

      // Access token expired — try to refresh proactively before rendering
      try {
        const { data } = await axios.post('/api/auth/refresh', { refreshToken: storedRefreshToken })
        const freshRole = (data.role as Role) ?? role
        localStorage.setItem('accessToken', data.accessToken)
        localStorage.setItem('refreshToken', data.refreshToken)
        localStorage.setItem('role', freshRole)
        setUser({ accessToken: data.accessToken, refreshToken: data.refreshToken, username, role: freshRole })
      } catch (err: unknown) {
        const status = (err as { response?: { status?: number } }).response?.status
        if (status && status >= 400 && status < 500) {
          // Token genuinely rejected by server — force re-login
          localStorage.clear()
        } else {
          // Network/server error — keep existing state and let interceptor handle it
          setUser({ accessToken: token, refreshToken: storedRefreshToken, username, role })
        }
      }

      setIsLoading(false)
    }

    init()
  }, [])

  const login = (authUser: AuthUser) => {
    queryClient.clear()
    localStorage.setItem('accessToken', authUser.accessToken)
    localStorage.setItem('refreshToken', authUser.refreshToken)
    localStorage.setItem('username', authUser.username)
    localStorage.setItem('role', authUser.role)
    setUser(authUser)
  }

  const logout = () => {
    queryClient.clear()
    localStorage.clear()
    setUser(null)
  }

  return (
    <AuthContext.Provider value={{ user, login, logout, isAuthenticated: !!user, isLoading }}>
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider')
  return ctx
}
