import http from './http'
import type {
  ApiEnvelope,
  MerchantSubscriptionList,
  Subscription,
} from '../types'

export async function fetchMySubscriptions(): Promise<Subscription[]> {
  const response = await http.get<ApiEnvelope<Subscription[]>>('/subscriptions/mine')
  return response.data.data
}

export async function createSubscription(payload: {
  spuId: number
  pickupSlot: string
  weekdays: string[]
  startDate: string
  quantity: number
}): Promise<Subscription> {
  const response = await http.post<ApiEnvelope<Subscription>>('/subscriptions', payload)
  return response.data.data
}

export async function pauseSubscription(id: number): Promise<Subscription> {
  const response = await http.post<ApiEnvelope<Subscription>>(`/subscriptions/${id}/pause`)
  return response.data.data
}

export async function resumeSubscription(id: number): Promise<Subscription> {
  const response = await http.post<ApiEnvelope<Subscription>>(`/subscriptions/${id}/resume`)
  return response.data.data
}

export async function cancelSubscription(id: number): Promise<Subscription> {
  const response = await http.post<ApiEnvelope<Subscription>>(`/subscriptions/${id}/cancel`)
  return response.data.data
}

export async function fetchMerchantSubscriptions(date?: string): Promise<MerchantSubscriptionList> {
  const response = await http.get<ApiEnvelope<MerchantSubscriptionList>>(
    '/merchant/subscriptions',
    { params: date ? { date } : undefined },
  )
  return response.data.data
}
