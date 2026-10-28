import http from './http'
import type { Address, AddressPayload, ApiEnvelope } from '../types'

export async function fetchAddresses(): Promise<Address[]> {
  const response = await http.get<ApiEnvelope<Address[]>>('/addresses')
  return response.data.data
}

export async function createAddress(payload: AddressPayload): Promise<Address> {
  const response = await http.post<ApiEnvelope<Address>>('/addresses', payload)
  return response.data.data
}

export async function updateAddress(id: number, payload: AddressPayload): Promise<Address> {
  const response = await http.put<ApiEnvelope<Address>>(`/addresses/${id}`, payload)
  return response.data.data
}

export async function deleteAddress(id: number): Promise<void> {
  await http.delete(`/addresses/${id}`)
}

export async function setDefaultAddress(id: number): Promise<Address> {
  const response = await http.put<ApiEnvelope<Address>>(`/addresses/${id}/default`)
  return response.data.data
}
