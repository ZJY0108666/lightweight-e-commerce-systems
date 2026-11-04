import http from './http'
import type {
  ApiEnvelope,
  DailyMenu,
  MerchantDailyMenu,
} from '../types'

export async function fetchDailyMenu(shopId: number | string, date?: string): Promise<DailyMenu> {
  const response = await http.get<ApiEnvelope<DailyMenu>>(`/shops/${shopId}/daily-menu`, {
    params: date ? { date } : undefined,
  })
  return response.data.data
}

export async function fetchMerchantDailyMenu(date?: string): Promise<MerchantDailyMenu> {
  const response = await http.get<ApiEnvelope<MerchantDailyMenu>>('/merchant/daily-menu', {
    params: date ? { date } : undefined,
  })
  return response.data.data
}

export async function saveMerchantDailyMenu(payload: {
  date: string
  cutoffAt: string
  pickupNote?: string
  published: boolean
  items: Array<{ spuId: number; quota: number; sortOrder: number }>
}): Promise<MerchantDailyMenu> {
  const response = await http.put<ApiEnvelope<MerchantDailyMenu>>(
    '/merchant/daily-menu',
    payload,
  )
  return response.data.data
}
