import http from './http'
import type {
  AfterSale,
  ApiEnvelope,
  Order,
  PageResult,
  ReshipAfterSalePayload,
  ShipPayload,
  SkuInfo,
} from '../types'

export async function fetchMerchantOrders(params: {
  status?: string
  keyword?: string
  from?: string
  to?: string
  page?: number
  size?: number
}): Promise<PageResult<Order>> {
  const response = await http.get<ApiEnvelope<PageResult<Order>>>('/merchant/orders', {
    params: {
      status: params.status || undefined,
      keyword: params.keyword || undefined,
      from: params.from || undefined,
      to: params.to || undefined,
      page: params.page ?? 1,
      size: params.size ?? 20,
    },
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

export async function fetchMerchantAfterSales(params: {
  status?: string
  keyword?: string
  from?: string
  to?: string
  page?: number
  size?: number
}): Promise<PageResult<AfterSale>> {
  const response = await http.get<ApiEnvelope<PageResult<AfterSale>>>('/merchant/after-sales', {
    params: {
      status: params.status || undefined,
      keyword: params.keyword || undefined,
      from: params.from || undefined,
      to: params.to || undefined,
      page: params.page ?? 1,
      size: params.size ?? 20,
    },
  })
  return response.data.data
}

export async function fetchMerchantAfterSale(afterSaleNo: string): Promise<AfterSale> {
  const response = await http.get<ApiEnvelope<AfterSale>>(`/merchant/after-sales/${afterSaleNo}`)
  return response.data.data
}

export async function fetchExchangeSkus(afterSaleNo: string): Promise<SkuInfo[]> {
  const response = await http.get<ApiEnvelope<SkuInfo[]>>(
    `/merchant/after-sales/${afterSaleNo}/exchange-skus`,
  )
  return response.data.data
}

export async function approveAfterSale(afterSaleNo: string): Promise<AfterSale> {
  const response = await http.post<ApiEnvelope<AfterSale>>(
    `/merchant/after-sales/${afterSaleNo}/approve`,
  )
  return response.data.data
}

export async function rejectAfterSale(afterSaleNo: string, reason: string): Promise<AfterSale> {
  const response = await http.post<ApiEnvelope<AfterSale>>(
    `/merchant/after-sales/${afterSaleNo}/reject`,
    { reason },
  )
  return response.data.data
}

export async function receiveAfterSale(afterSaleNo: string): Promise<AfterSale> {
  const response = await http.post<ApiEnvelope<AfterSale>>(
    `/merchant/after-sales/${afterSaleNo}/receive`,
  )
  return response.data.data
}

export async function reshipAfterSale(
  afterSaleNo: string,
  payload: ReshipAfterSalePayload,
): Promise<AfterSale> {
  const response = await http.post<ApiEnvelope<AfterSale>>(
    `/merchant/after-sales/${afterSaleNo}/reship`,
    payload,
  )
  return response.data.data
}

export async function completeAfterSaleRefund(afterSaleNo: string): Promise<AfterSale> {
  const response = await http.post<ApiEnvelope<AfterSale>>(
    `/merchant/after-sales/${afterSaleNo}/complete-refund`,
  )
  return response.data.data
}
