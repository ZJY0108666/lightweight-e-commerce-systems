import http from './http'
import type { ApiEnvelope, CustomerSegmentList } from '../types'

export async function fetchCustomerSegments(): Promise<CustomerSegmentList> {
  const response = await http.get<ApiEnvelope<CustomerSegmentList>>('/merchant/customers/segments')
  return response.data.data
}

export async function remindCustomers(userIds: number[]): Promise<number> {
  const response = await http.post<ApiEnvelope<{ sent: number }>>('/merchant/customers/remind', {
    userIds,
  })
  return response.data.data.sent
}
