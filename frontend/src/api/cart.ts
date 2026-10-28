import http from './http'
import type { ApiEnvelope, CartItem } from '../types'

export async function fetchCart(): Promise<CartItem[]> {
  const response = await http.get<ApiEnvelope<CartItem[]>>('/cart')
  return response.data.data
}

export async function fetchCartCount(): Promise<number> {
  const response = await http.get<ApiEnvelope<{ count: number }>>('/cart/count')
  return response.data.data.count
}

export async function addCart(skuId: number, quantity: number): Promise<CartItem> {
  const response = await http.post<ApiEnvelope<CartItem>>('/cart', { skuId, quantity })
  return response.data.data
}

export async function updateCart(id: number, quantity: number): Promise<CartItem> {
  const response = await http.put<ApiEnvelope<CartItem>>(`/cart/${id}`, { quantity })
  return response.data.data
}

export async function removeCart(id: number): Promise<void> {
  await http.delete(`/cart/${id}`)
}
