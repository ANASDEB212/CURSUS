import api from '../axios.config'
import type { LoginRequest, AuthResponse } from '@/types/auth.types'

export interface ProfileResponse {
  userId: number
  username: string
  email: string
  role: string
  firstName: string
  lastName: string
  phone?: string
  cne?: string
  groupName?: string
  departmentId?: number
  departmentName?: string
  academicYearLabel?: string
}

export const authService = {
  login: (data: LoginRequest) =>
    api.post<AuthResponse>('/auth/login', data).then((r) => r.data),

  getProfile: () =>
    api.get<ProfileResponse>('/profile/me').then((r) => r.data),

  refresh: (refreshToken: string) =>
    api.post<AuthResponse>('/auth/refresh', { refreshToken }).then((r) => r.data),

  changePassword: (data: { currentPassword: string; newPassword: string }) =>
    api.post('/auth/change-password', data),

  resetPasswordRequest: (email: string) =>
    api.post('/auth/reset-password/request', { email }),

  resetPasswordConfirm: (token: string, newPassword: string) =>
    api.post('/auth/reset-password/confirm', { token, newPassword }),
}
