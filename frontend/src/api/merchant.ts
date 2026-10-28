import http from './http'
import type { ApiEnvelope, Order, PageResult, ShipPayload } from '../types'

export async function fetchMerchantOrders(
  status: string,
  page = 1,
  size = 20,
): Promise<PageResult<Order>> {
  const response = await http.get<ApiEnvelope<PageResult<Order>>>('/merchant/orders', {
    params: { status: status || undefined, page, size },
  })
  return response.data.data
}

export async function fetchMerchantOrder(orderNo: string): Promise<Order> {
  const response = await http.get<ApiEnvelope<Order>>(`/merchant/orders/${orderNo}`)
  return response.data.data
}

export async function shipOrder(orderNo: string, payload: ShipPayload): Promise<Order> {
  const response = await http.post<ApiEnvelope<Order>>(`/merchant/orders/${orderNo}/ship`, payload)
  return response.data.data
}
