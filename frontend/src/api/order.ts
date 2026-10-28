import http from './http'
import type { ApiEnvelope, CreateOrderPayload, Order, PageResult } from '../types'

export async function createOrder(payload: CreateOrderPayload): Promise<Order> {
  const response = await http.post<ApiEnvelope<Order>>('/orders', payload)
  return response.data.data
}

export async function fetchOrders(
  status: string,
  page = 1,
  size = 10,
): Promise<PageResult<Order>> {
  const response = await http.get<ApiEnvelope<PageResult<Order>>>('/orders', {
    params: { status: status || undefined, page, size },
  })
  return response.data.data
}

export async function fetchOrder(orderNo: string): Promise<Order> {
  const response = await http.get<ApiEnvelope<Order>>(`/orders/${orderNo}`)
  return response.data.data
}

export async function cancelOrder(orderNo: string): Promise<Order> {
  const response = await http.post<ApiEnvelope<Order>>(`/orders/${orderNo}/cancel`)
  return response.data.data
}

export async function payOrder(orderNo: string, result: 'SUCCESS' | 'FAILURE'): Promise<Order> {
  const response = await http.post<ApiEnvelope<Order>>(`/orders/${orderNo}/pay`, { result })
  return response.data.data
}

export async function confirmOrder(orderNo: string): Promise<Order> {
  const response = await http.post<ApiEnvelope<Order>>(`/orders/${orderNo}/confirm`)
  return response.data.data
}
