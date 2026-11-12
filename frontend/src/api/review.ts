import http from './http'
import type {
  ApiEnvelope,
  PageResult,
  ProductReviews,
  Review,
  ReviewReport,
} from '../types'

export async function fetchProductReviews(
  shopId: number | string,
  spuId: number | string,
  page = 1,
  size = 5,
): Promise<ProductReviews> {
  const response = await http.get<ApiEnvelope<ProductReviews>>(
    `/shops/${shopId}/products/${spuId}/reviews`,
    { params: { page, size } },
  )
  return response.data.data
}

export async function submitReview(
  orderNo: string,
  payload: { orderItemId: number; rating: number; content: string; images?: string[] },
): Promise<Review> {
  const response = await http.post<ApiEnvelope<Review>>(`/orders/${orderNo}/reviews`, payload)
  return response.data.data
}

export async function uploadReviewImage(file: File): Promise<string> {
  const form = new FormData()
  form.append('file', file)
  const response = await http.post<ApiEnvelope<{ url: string }>>('/reviews/images', form)
  return response.data.data.url
}

export async function fetchMyReviews(page = 1, size = 10): Promise<PageResult<Review>> {
  const response = await http.get<ApiEnvelope<PageResult<Review>>>('/reviews/mine', {
    params: { page, size },
  })
  return response.data.data
}

export async function fetchOrderReviews(orderNo: string): Promise<Review[]> {
  const response = await http.get<ApiEnvelope<Review[]>>(`/orders/${orderNo}/reviews`)
  return response.data.data
}

export async function reportReview(reviewId: number, reason: string): Promise<Review> {
  const response = await http.post<ApiEnvelope<Review>>(`/reviews/${reviewId}/report`, { reason })
  return response.data.data
}

export async function fetchMerchantReviews(
  replyStatus: string,
  keyword: string,
  page = 1,
  size = 10,
): Promise<PageResult<Review>> {
  const response = await http.get<ApiEnvelope<PageResult<Review>>>('/merchant/reviews', {
    params: { replyStatus: replyStatus || undefined, keyword: keyword || undefined, page, size },
  })
  return response.data.data
}

export async function replyReview(reviewId: number, content: string): Promise<Review> {
  const response = await http.post<ApiEnvelope<Review>>(`/merchant/reviews/${reviewId}/reply`, {
    content,
  })
  return response.data.data
}

export async function fetchAdminReviews(
  hidden: boolean | null,
  keyword: string,
  page = 1,
  size = 10,
): Promise<PageResult<Review>> {
  const response = await http.get<ApiEnvelope<PageResult<Review>>>('/admin/reviews', {
    params: {
      hidden: hidden === null ? undefined : hidden,
      keyword: keyword || undefined,
      page,
      size,
    },
  })
  return response.data.data
}

export async function hideReview(reviewId: number, reason: string): Promise<Review> {
  const response = await http.post<ApiEnvelope<Review>>(`/admin/reviews/${reviewId}/hide`, {
    reason,
  })
  return response.data.data
}

export async function fetchReports(
  status: string,
  page = 1,
  size = 10,
): Promise<PageResult<ReviewReport>> {
  const response = await http.get<ApiEnvelope<PageResult<ReviewReport>>>('/admin/reports', {
    params: { status: status || undefined, page, size },
  })
  return response.data.data
}

export async function handleReport(
  reportId: number,
  action: 'HIDE_REVIEW' | 'REJECT',
  reason: string,
): Promise<ReviewReport> {
  const response = await http.post<ApiEnvelope<ReviewReport>>(
    `/admin/reports/${reportId}/handle`,
    { action, reason },
  )
  return response.data.data
}
