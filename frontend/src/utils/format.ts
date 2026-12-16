import type { AfterSaleStatus, AfterSaleType, OrderStatus } from '../types'

export function formatPrice(cents: number): string {
  return `¥${(cents / 100).toFixed(2)}`
}

export function splitPrice(cents: number): { symbol: string; whole: string; decimal: string } {
  const formatted = (cents / 100).toFixed(2)
  const [whole = '0', frac = '00'] = formatted.split('.')
  return {
    symbol: '¥',
    whole,
    decimal: `.${frac}`,
  }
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
  { value: 'AFTER_SALE', label: '售后中' },
  { value: 'REFUNDED', label: '已退款' },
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

export const afterSaleTypeLabels: Record<AfterSaleType, string> = {
  ONLY_REFUND: '仅退款',
  RETURN_REFUND: '退货退款',
  EXCHANGE: '换货',
}

export const afterSaleStatusLabels: Record<AfterSaleStatus, string> = {
  PENDING_MERCHANT_REVIEW: '待商家审核',
  PENDING_BUYER_RETURN: '待买家退货',
  PENDING_MERCHANT_RECEIPT: '待商家收货',
  PENDING_RESHIP: '待商家补发',
  REFUNDING: '退款中',
  COMPLETED: '售后完成',
  REJECTED: '已拒绝',
  CLOSED: '已关闭',
}

export const afterSaleStatusOptions: Array<{ value: AfterSaleStatus | ''; label: string }> = [
  { value: '', label: '全部' },
  { value: 'PENDING_MERCHANT_REVIEW', label: '待商家审核' },
  { value: 'PENDING_BUYER_RETURN', label: '待买家退货' },
  { value: 'PENDING_MERCHANT_RECEIPT', label: '待商家收货' },
  { value: 'PENDING_RESHIP', label: '待商家补发' },
  { value: 'REFUNDING', label: '退款中' },
  { value: 'COMPLETED', label: '售后完成' },
  { value: 'REJECTED', label: '已拒绝' },
  { value: 'CLOSED', label: '已关闭' },
]

export function afterSaleStatusTagType(
  status: AfterSaleStatus,
): 'success' | 'warning' | 'info' | 'danger' | 'primary' {
  switch (status) {
    case 'PENDING_MERCHANT_REVIEW':
    case 'PENDING_BUYER_RETURN':
    case 'PENDING_MERCHANT_RECEIPT':
    case 'PENDING_RESHIP':
      return 'warning'
    case 'REFUNDING':
      return 'primary'
    case 'COMPLETED':
      return 'success'
    case 'REJECTED':
      return 'danger'
    case 'CLOSED':
      return 'info'
    default:
      return 'info'
  }
}

export function afterSaleStatusBadgeClass(
  status: AfterSaleStatus,
): 'pending' | 'refunding' | 'completed' | 'rejected' | 'closed' {
  switch (status) {
    case 'PENDING_MERCHANT_REVIEW':
    case 'PENDING_BUYER_RETURN':
    case 'PENDING_MERCHANT_RECEIPT':
    case 'PENDING_RESHIP':
      return 'pending'
    case 'REFUNDING':
      return 'refunding'
    case 'COMPLETED':
      return 'completed'
    case 'REJECTED':
      return 'rejected'
    case 'CLOSED':
      return 'closed'
    default:
      return 'closed'
  }
}
