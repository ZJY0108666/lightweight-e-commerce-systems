import http from './http'
import type { ApiEnvelope, Message, PageResult } from '../types'

export async function fetchMessages(
  type: string,
  page = 1,
  size = 10,
): Promise<PageResult<Message>> {
  const response = await http.get<ApiEnvelope<PageResult<Message>>>('/messages', {
    params: { type: type || undefined, page, size },
  })
  return response.data.data
}

export async function fetchUnreadCount(): Promise<number> {
  const response = await http.get<ApiEnvelope<{ count: number }>>('/messages/unread-count')
  return response.data.data.count
}

export async function markMessageRead(id: number): Promise<Message> {
  const response = await http.post<ApiEnvelope<Message>>(`/messages/${id}/read`)
  return response.data.data
}

export async function markAllMessagesRead(): Promise<number> {
  const response = await http.post<ApiEnvelope<{ updated: number }>>('/messages/read-all')
  return response.data.data.updated
}
