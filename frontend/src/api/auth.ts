import http from './http'
import type { ApiEnvelope, AuthUser, HealthInfo, RegisterPayload } from '../types'

export async function loginApi(username: string, password: string): Promise<AuthUser> {
  const response = await http.post<ApiEnvelope<AuthUser>>('/auth/login', { username, password })
  return response.data.data
}

export async function registerApi(payload: RegisterPayload): Promise<AuthUser> {
  const response = await http.post<ApiEnvelope<AuthUser>>('/auth/register', payload)
  return response.data.data
}

export async function meApi(): Promise<AuthUser> {
  const response = await http.get<ApiEnvelope<AuthUser>>('/auth/me')
  return response.data.data
}

export async function logoutApi(): Promise<void> {
  await http.post('/auth/logout')
}

export async function healthApi(): Promise<HealthInfo> {
  const response = await http.get<ApiEnvelope<HealthInfo>>('/health')
  return response.data.data
}
