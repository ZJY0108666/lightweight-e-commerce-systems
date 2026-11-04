import http from './http'
import type { ApiEnvelope, Category, PageResult, ProductDetail, ProductSummary, ShopInfo } from '../types'

export async function fetchShops(): Promise<ShopInfo[]> {
  const response = await http.get<ApiEnvelope<ShopInfo[]>>('/shops')
  return response.data.data
}

export async function fetchShop(shopId: number | string): Promise<ShopInfo> {
  const response = await http.get<ApiEnvelope<ShopInfo>>(`/shops/${shopId}`)
  return response.data.data
}

export async function fetchCategories(): Promise<Category[]> {
  const response = await http.get<ApiEnvelope<Category[]>>('/categories')
  return response.data.data
}

export async function fetchProducts(shopId: number | string, params: {
  keyword?: string
  categoryId?: number
  sort?: string
  minPriceCents?: number
  maxPriceCents?: number
  inStock?: boolean
  goal?: string
  dietTag?: string
  page?: number
  size?: number
}): Promise<PageResult<ProductSummary>> {
  const response = await http.get<ApiEnvelope<PageResult<ProductSummary>>>(
    `/shops/${shopId}/products`,
    { params },
  )
  return response.data.data
}

export async function fetchProduct(
  shopId: number | string,
  id: number | string,
): Promise<ProductDetail> {
  const response = await http.get<ApiEnvelope<ProductDetail>>(
    `/shops/${shopId}/products/${id}`,
  )
  return response.data.data
}
