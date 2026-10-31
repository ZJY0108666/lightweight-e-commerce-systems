import http from './http'
import type { ApiEnvelope, CreateOrderPayload, Order, PageResult } from '../types'

export async function createOrder(payload: CreateOrderPayload): Promise<Order> {
  const response = await http.post<ApiEnvelope<Order>>('/orders', payload)
  return response.data.data
}

export async function fetchOrders(params: {
  status?: string
  keyword?: string
  from?: string
  to?: string
  page?: number
  size?: number
}): Promise<PageResult<Order>> {
  const response = await http.get<ApiEnvelope<PageResult<Order>>>('/orders', {
    params: {
      status: params.status || undefined,
      keyword: params.keyword || undefined,
      from: params.from || undefined,
      to: params.to || undefined,
      page: params.page ?? 1,
      size: params.size ?? 10,
    },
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
