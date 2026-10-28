import http from './http'
import type {
  AfterSale,
  ApiEnvelope,
  ApplyAfterSalePayload,
  PageResult,
  ReturnLogisticsPayload,
} from '../types'

export async function applyAfterSale(orderNo: string, payload: ApplyAfterSalePayload): Promise<AfterSale> {
  const response = await http.post<ApiEnvelope<AfterSale>>(`/orders/${orderNo}/after-sales`, payload)
  return response.data.data
}

export async function fetchAfterSales(
  status: string,
  page = 1,
  size = 10,
): Promise<PageResult<AfterSale>> {
  const response = await http.get<ApiEnvelope<PageResult<AfterSale>>>('/after-sales', {
    params: { status: status || undefined, page, size },
  })
  return response.data.data
}

export async function fetchAfterSale(afterSaleNo: string): Promise<AfterSale> {
  const response = await http.get<ApiEnvelope<AfterSale>>(`/after-sales/${afterSaleNo}`)
  return response.data.data
}

export async function fetchAfterSaleByOrder(orderNo: string): Promise<AfterSale> {
  const response = await http.get<ApiEnvelope<AfterSale>>(`/after-sales/by-order/${orderNo}`)
  return response.data.data
}

export async function cancelAfterSale(afterSaleNo: string): Promise<AfterSale> {
  const response = await http.post<ApiEnvelope<AfterSale>>(`/after-sales/${afterSaleNo}/cancel`)
  return response.data.data
}

export async function submitReturnLogistics(
  afterSaleNo: string,
  payload: ReturnLogisticsPayload,
): Promise<AfterSale> {
  const response = await http.post<ApiEnvelope<AfterSale>>(
    `/after-sales/${afterSaleNo}/return-logistics`,
    payload,
  )
  return response.data.data
}
