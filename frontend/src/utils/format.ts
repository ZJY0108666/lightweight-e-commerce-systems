import type { OrderStatus } from '../types'

export function formatPrice(cents: number): string {
  return `¥${(cents / 100).toFixed(2)}`
}

export function formatDateTime(value: string | null | undefined): string {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return date.toLocaleString('zh-CN', { hour12: false })
}

export const orderStatusLabels: Record<OrderStatus, string> = {
  PENDING_PAYMENT: '待支付',
  PENDING_SHIPMENT: '待发货',
  PENDING_RECEIPT: '待收货',
  COMPLETED: '已完成',
  AFTER_SALE: '售后中',
  REFUNDED: '已退款',
  CANCELLED: '已取消',
}

export const orderStatusOptions: Array<{ value: OrderStatus | ''; label: string }> = [
  { value: '', label: '全部' },
  { value: 'PENDING_PAYMENT', label: '待支付' },
  { value: 'PENDING_SHIPMENT', label: '待发货' },
  { value: 'PENDING_RECEIPT', label: '待收货' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'CANCELLED', label: '已取消' },
]

export function orderStatusTagType(status: OrderStatus): 'success' | 'warning' | 'info' | 'danger' | 'primary' {
  switch (status) {
    case 'PENDING_PAYMENT':
      return 'warning'
    case 'PENDING_SHIPMENT':
      return 'primary'
    case 'PENDING_RECEIPT':
      return 'primary'
    case 'COMPLETED':
      return 'success'
    case 'CANCELLED':
      return 'info'
    case 'AFTER_SALE':
      return 'danger'
    case 'REFUNDED':
      return 'info'
    default:
      return 'info'
  }
}
