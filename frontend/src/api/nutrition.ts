import http from './http'
import type {
  ApiEnvelope,
  HealthGoal,
  NutritionPlan,
  NutritionistRecommendation,
  PlanSubscribeDay,
  PlanSubscribeResult,
} from '../types'

export async function fetchNutritionistRecommendation(
  shopId: number | string,
  question?: string,
  excludeSpuIds?: number[],
): Promise<NutritionistRecommendation> {
  const response = await http.post<ApiEnvelope<NutritionistRecommendation>>('/ai/nutritionist', {
    shopId: Number(shopId),
    question: question?.trim() || undefined,
    excludeSpuIds: excludeSpuIds && excludeSpuIds.length > 0 ? excludeSpuIds : undefined,
  })
  return response.data.data
}

export async function fetchNutritionPlan(
  shopId: number | string,
  goal?: HealthGoal,
): Promise<NutritionPlan> {
  const response = await http.get<ApiEnvelope<NutritionPlan>>('/nutrition-plan', {
    params: { shopId: Number(shopId), ...(goal ? { goal } : {}) },
  })
  return response.data.data
}

export async function subscribeNutritionPlan(payload: {
  shopId: number
  pickupSlot: string
  quantity: number
  days: PlanSubscribeDay[]
}): Promise<PlanSubscribeResult> {
  const response = await http.post<ApiEnvelope<PlanSubscribeResult>>(
    '/nutrition-plan/subscribe',
    payload,
  )
  return response.data.data
}
