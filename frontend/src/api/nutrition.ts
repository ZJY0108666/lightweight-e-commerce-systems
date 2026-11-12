import http from './http'
import type { ApiEnvelope, NutritionistRecommendation } from '../types'

export async function fetchNutritionistRecommendation(
  shopId: number | string,
  question?: string,
): Promise<NutritionistRecommendation> {
  const response = await http.post<ApiEnvelope<NutritionistRecommendation>>('/ai/nutritionist', {
    shopId: Number(shopId),
    question: question?.trim() || undefined,
  })
  return response.data.data
}
