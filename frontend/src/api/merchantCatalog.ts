import http from './http'
import type {
  ApiEnvelope,
  MerchantInventoryItem,
  MerchantOverview,
  MerchantProductDetail,
  MerchantProductSummary,
  MerchantShop,
  PageResult,
  SaveProductPayload,
  SpuStatus,
  StockLog,
} from '../types'

export async function fetchMerchantShop(): Promise<MerchantShop> {
  const response = await http.get<ApiEnvelope<MerchantShop>>('/merchant/shop')
  return response.data.data
}

export async function updateMerchantShop(payload: {
  name: string
  intro?: string
  contact?: string
  returnAddress?: string
}): Promise<MerchantShop> {
  const response = await http.put<ApiEnvelope<MerchantShop>>('/merchant/shop', payload)
  return response.data.data
}

export async function fetchMerchantProducts(params: {
  status?: string
  keyword?: string
  page?: number
  size?: number
}): Promise<PageResult<MerchantProductSummary>> {
  const response = await http.get<ApiEnvelope<PageResult<MerchantProductSummary>>>(
    '/merchant/products',
    { params },
  )
  return response.data.data
}

export async function fetchMerchantProduct(id: number | string): Promise<MerchantProductDetail> {
  const response = await http.get<ApiEnvelope<MerchantProductDetail>>(`/merchant/products/${id}`)
  return response.data.data
}

export async function createMerchantProduct(
  payload: SaveProductPayload,
): Promise<MerchantProductDetail> {
  const response = await http.post<ApiEnvelope<MerchantProductDetail>>(
    '/merchant/products',
    payload,
  )
  return response.data.data
}

export async function updateMerchantProduct(
  id: number | string,
  payload: SaveProductPayload,
): Promise<MerchantProductDetail> {
  const response = await http.put<ApiEnvelope<MerchantProductDetail>>(
    `/merchant/products/${id}`,
    payload,
  )
  return response.data.data
}

export async function updateMerchantProductStatus(
  id: number,
  status: Extract<SpuStatus, 'ON_SALE' | 'OFF_SALE'>,
): Promise<MerchantProductDetail> {
  const response = await http.post<ApiEnvelope<MerchantProductDetail>>(
    `/merchant/products/${id}/status`,
    { status },
  )
  return response.data.data
}

export async function uploadProductImage(file: File): Promise<string> {
  const form = new FormData()
  form.append('file', file)
  const response = await http.post<ApiEnvelope<{ url: string }>>(
    '/merchant/products/image',
    form,
    { headers: { 'Content-Type': 'multipart/form-data' } },
  )
  return response.data.data.url
}

export async function fetchMerchantInventory(params: {
  keyword?: string
  stockState?: 'LOW' | 'OUT'
  page?: number
  size?: number
}): Promise<PageResult<MerchantInventoryItem>> {
  const response = await http.get<ApiEnvelope<PageResult<MerchantInventoryItem>>>(
    '/merchant/inventory',
    { params },
  )
  return response.data.data
}

export async function adjustSkuStock(
  skuId: number,
  stock: number,
  reason: string,
): Promise<MerchantInventoryItem> {
  const response = await http.post<ApiEnvelope<MerchantInventoryItem>>(
    `/merchant/inventory/${skuId}/stock`,
    { stock, reason },
  )
  return response.data.data
}

export async function fetchStockLogs(
  page = 1,
  size = 20,
): Promise<PageResult<StockLog>> {
  const response = await http.get<ApiEnvelope<PageResult<StockLog>>>('/merchant/inventory/logs', {
    params: { page, size },
  })
  return response.data.data
}

export async function fetchMerchantOverview(): Promise<MerchantOverview> {
  const response = await http.get<ApiEnvelope<MerchantOverview>>('/merchant/overview')
  return response.data.data
}
