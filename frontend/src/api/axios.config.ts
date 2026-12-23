import axios from 'axios'
import { queryClient } from '@/lib/queryClient'

const api = axios.create({
  baseURL: '/api',
})

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('accessToken')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

// Mutex: only one refresh in-flight at a time; others wait for it
let isRefreshing = false
let pendingRequests: ((token: string) => void)[] = []

function notifyPending(token: string) {
  pendingRequests.forEach((cb) => cb(token))
  pendingRequests = []
}

function clearSession() {
  queryClient.clear()
  localStorage.clear()
  window.location.href = '/login'
}

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const original = error.config

    if (error.response?.status !== 401 || original._retry) {
      return Promise.reject(error)
    }

    original._retry = true

    const refreshToken = localStorage.getItem('refreshToken')
    if (!refreshToken) {
      clearSession()
      return Promise.reject(error)
    }

    // If a refresh is already running, queue this request behind it
    if (isRefreshing) {
      return new Promise((resolve) => {
        pendingRequests.push((newToken: string) => {
          original.headers.Authorization = `Bearer ${newToken}`
          resolve(api(original))
        })
      })
    }

    isRefreshing = true

    try {
      const { data } = await axios.post('/api/auth/refresh', { refreshToken })
      const newAccessToken: string = data.accessToken
      const newRefreshToken: string = data.refreshToken

      localStorage.setItem('accessToken', newAccessToken)
      localStorage.setItem('refreshToken', newRefreshToken)

      isRefreshing = false
      notifyPending(newAccessToken)

      original.headers.Authorization = `Bearer ${newAccessToken}`
      return api(original)
    } catch (refreshError: unknown) {
      isRefreshing = false
      pendingRequests = []

      // Only clear session when the server explicitly rejects the refresh token (4xx)
      // On network errors or server errors (5xx), keep the session and let the user retry
      const status = (refreshError as { response?: { status?: number } }).response?.status
      if (status && status >= 400 && status < 500) {
        clearSession()
      }

      return Promise.reject(refreshError)
    }
  }
)

export default api
