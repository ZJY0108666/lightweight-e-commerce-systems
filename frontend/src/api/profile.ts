import http from './http'
import type { ApiEnvelope, Profile } from '../types'

export async function fetchProfile(): Promise<Profile> {
  const response = await http.get<ApiEnvelope<Profile>>('/profile')
  return response.data.data
}

export async function updateProfile(nickname: string): Promise<Profile> {
  const response = await http.put<ApiEnvelope<Profile>>('/profile', { nickname })
  return response.data.data
}

export async function changePassword(oldPassword: string, newPassword: string): Promise<void> {
  await http.put('/profile/password', { oldPassword, newPassword })
}
