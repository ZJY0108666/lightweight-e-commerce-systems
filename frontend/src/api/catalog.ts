import http from './http'
import type { ApiEnvelope, Category, PageResult, ProductDetail, ProductSummary, ShopInfo } from '../types'

export async function fetchShop(): Promise<ShopInfo> {
  const response = await http.get<ApiEnvelope<ShopInfo>>('/shop')
  return response.data.data
}

export async function fetchCategories(): Promise<Category[]> {
  const response = await http.get<ApiEnvelope<Category[]>>('/categories')
  return response.data.data
}

export async function fetchProducts(params: {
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
  const response = await http.get<ApiEnvelope<PageResult<ProductSummary>>>('/products', { params })
  return response.data.data
}

export async function fetchProduct(id: number | string): Promise<ProductDetail> {
  const response = await http.get<ApiEnvelope<ProductDetail>>(`/products/${id}`)
  return response.data.data
}
