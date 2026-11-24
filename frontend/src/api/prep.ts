import http from './http'
import type { ApiEnvelope, Ingredient, MerchantPrepSummary } from '../types'

export interface IngredientPayload {
  name: string
  quantityPerPortion: number
  unit: string
}

export interface PurchaseItemPayload {
  name: string
  quantity: number
  unit: string
}

export async function fetchPrepSummary(date?: string): Promise<MerchantPrepSummary> {
  const response = await http.get<ApiEnvelope<MerchantPrepSummary>>('/merchant/prep', {
    params: date ? { date } : undefined,
  })
  return response.data.data
}

export async function fetchIngredients(spuId: number): Promise<Ingredient[]> {
  const response = await http.get<ApiEnvelope<Ingredient[]>>(
    `/merchant/products/${spuId}/ingredients`,
  )
  return response.data.data
}

export async function saveIngredients(
  spuId: number,
  items: IngredientPayload[],
): Promise<Ingredient[]> {
  const response = await http.put<ApiEnvelope<Ingredient[]>>(
    `/merchant/products/${spuId}/ingredients`,
    { items },
  )
  return response.data.data
}

export async function savePurchase(
  date: string,
  items: PurchaseItemPayload[],
  note?: string,
): Promise<MerchantPrepSummary> {
  const response = await http.post<ApiEnvelope<MerchantPrepSummary>>(
    '/merchant/prep/purchase',
    { date, items, note: note?.trim() || undefined },
  )
  return response.data.data
}

export async function resetPurchase(date: string): Promise<MerchantPrepSummary> {
  const response = await http.delete<ApiEnvelope<MerchantPrepSummary>>(
    '/merchant/prep/purchase',
    { params: { date } },
  )
  return response.data.data
}

export async function lockSnapshot(date: string): Promise<MerchantPrepSummary> {
  const response = await http.post<ApiEnvelope<MerchantPrepSummary>>(
    '/merchant/prep/snapshot',
    {},
    { params: { date } },
  )
  return response.data.data
}
