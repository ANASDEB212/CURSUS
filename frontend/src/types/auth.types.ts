import { Role } from './enums'

export interface LoginRequest {
  username: string
  password: string
}

export interface AuthResponse {
  accessToken: string
  refreshToken: string
  username: string
  role: Role
}

export interface AuthUser {
  username: string
  role: Role
  accessToken: string
  refreshToken: string
}
