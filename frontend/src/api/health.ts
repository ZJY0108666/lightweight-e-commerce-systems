import http from './http'
import type { ApiEnvelope, HealthProfile, SaveHealthProfilePayload } from '../types'

export async function fetchHealthProfile(): Promise<HealthProfile> {
  const response = await http.get<ApiEnvelope<HealthProfile>>('/health-profile')
  return response.data.data
}

export async function saveHealthProfile(
  payload: SaveHealthProfilePayload,
): Promise<HealthProfile> {
  const response = await http.put<ApiEnvelope<HealthProfile>>('/health-profile', payload)
  return response.data.data
}
