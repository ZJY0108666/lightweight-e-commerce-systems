import http from './http'
import type {
  AiDailyBrief,
  AiPoster,
  AiReviewReply,
  ApiEnvelope,
} from '../types'

export async function fetchAiDailyBrief(date?: string): Promise<AiDailyBrief> {
  const response = await http.get<ApiEnvelope<AiDailyBrief>>('/merchant/ai/daily-brief', {
    params: date ? { date } : undefined,
  })
  return response.data.data
}

export async function generateReviewReply(reviewId: number): Promise<AiReviewReply> {
  const response = await http.post<ApiEnvelope<AiReviewReply>>('/merchant/ai/review-reply', {
    reviewId,
  })
  return response.data.data
}

export async function fetchAiPoster(date?: string): Promise<AiPoster> {
  const response = await http.get<ApiEnvelope<AiPoster>>('/merchant/ai/poster', {
    params: date ? { date } : undefined,
  })
  return response.data.data
}
