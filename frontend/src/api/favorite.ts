import http from './http'
import type { ApiEnvelope, ProductSummary } from '../types'

export async function fetchFavorites(): Promise<ProductSummary[]> {
  const response = await http.get<ApiEnvelope<ProductSummary[]>>('/favorites')
  return response.data.data
}

export async function addFavorite(spuId: number): Promise<ProductSummary> {
  const response = await http.post<ApiEnvelope<ProductSummary>>(`/favorites/${spuId}`)
  return response.data.data
}

export async function removeFavorite(spuId: number): Promise<void> {
  await http.delete(`/favorites/${spuId}`)
}
