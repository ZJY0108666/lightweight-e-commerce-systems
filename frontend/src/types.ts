export type Role = 'CONSUMER' | 'MERCHANT' | 'ADMIN'

export interface AuthUser {
  id: number
  username: string
  nickname: string
  role: Role
  roleLabel: string
  shopId: number | null
}

export interface ApiEnvelope<T> {
  code: number
  message: string
  data: T
}

export interface RegisterPayload {
  username: string
  password: string
  nickname: string
  phone?: string
}

export interface HealthInfo {
  status: string
  app: string
  time: string
}

export interface PageResult<T> {
  items: T[]
  total: number
  page: number
  size: number
}

export interface Category {
  id: number
  name: string
}

export interface ShopInfo {
  id: number
  name: string
  intro: string
  contact: string
}

export interface SkuInfo {
  id: number
  name: string
  priceCents: number
  stock: number
}

export interface ProductSummary {
  id: number
  title: string
  subtitle: string
  mainImage: string
  priceCents: number
  totalStock: number
  soldOut: boolean
  valid: boolean
  categoryId: number
  categoryName: string
}

export interface ProductDetail {
  id: number
  title: string
  subtitle: string
  description: string
  mainImage: string
  categoryId: number
  categoryName: string
  shopName: string
  priceCents: number
  totalStock: number
  soldOut: boolean
  skus: SkuInfo[]
}

export interface CartItem {
  id: number
  skuId: number
  spuId: number
  spuTitle: string
  skuName: string
  mainImage: string
  priceCents: number
  quantity: number
  stock: number
  valid: boolean
  invalidReason: string | null
  subtotalCents: number
}

export interface Address {
  id: number
  receiver: string
  phone: string
  addressLine: string
  isDefault: boolean
}

export interface AddressPayload {
  receiver: string
  phone: string
  addressLine: string
  isDefault: boolean
}

export interface Profile {
  id: number
  username: string
  nickname: string
  phoneMasked: string
  roleLabel: string
  shopId: number | null
}

export type OrderStatus =
  | 'PENDING_PAYMENT'
  | 'PENDING_SHIPMENT'
  | 'PENDING_RECEIPT'
  | 'COMPLETED'
  | 'AFTER_SALE'
  | 'REFUNDED'
  | 'CANCELLED'

export interface OrderItem {
  spuId: number
  skuId: number
  spuTitle: string
  skuName: string
  mainImage: string
  priceCents: number
  quantity: number
  subtotalCents: number
}

export interface Order {
  orderNo: string
  status: OrderStatus
  statusLabel: string
  totalCents: number
  receiver: string
  phone: string
  addressLine: string
  logisticsCompany: string | null
  logisticsNo: string | null
  createdAt: string
  paidAt: string | null
  shippedAt: string | null
  completedAt: string | null
  cancelDeadline: string | null
  autoConfirmDeadline: string | null
  items: OrderItem[]
}

export interface CreateOrderPayload {
  addressId: number
  items: Array<{ skuId: number; quantity: number }>
  clientRequestId: string
}

export interface ShipPayload {
  logisticsCompany: string
  logisticsNo: string
}

export type AfterSaleType = 'ONLY_REFUND' | 'RETURN_REFUND' | 'EXCHANGE'

export type AfterSaleStatus =
  | 'PENDING_MERCHANT_REVIEW'
  | 'PENDING_BUYER_RETURN'
  | 'PENDING_MERCHANT_RECEIPT'
  | 'PENDING_RESHIP'
  | 'REFUNDING'
  | 'COMPLETED'
  | 'REJECTED'
  | 'CLOSED'

export interface AfterSale {
  afterSaleNo: string
  orderNo: string
  type: AfterSaleType
  typeLabel: string
  status: AfterSaleStatus
  statusLabel: string
  reason: string
  refundAmountCents: number
  preOrderStatus: OrderStatus
  receiver: string
  phone: string
  addressLine: string
  returnAddress: string | null
  returnLogisticsCompany: string | null
  returnLogisticsNo: string | null
  exchangeSkuId: number | null
  exchangeSkuName: string | null
  exchangeQuantity: number | null
  reshipLogisticsCompany: string | null
  reshipLogisticsNo: string | null
  rejectReason: string | null
  createdAt: string
  reviewedAt: string | null
  returnShippedAt: string | null
  receivedAt: string | null
  completedAt: string | null
  closedAt: string | null
  reviewDeadline: string | null
  returnDeadline: string | null
  receiptDeadline: string | null
  reshipRemindAt: string | null
  items: OrderItem[]
}

export interface ApplyAfterSalePayload {
  type: AfterSaleType
  reason: string
}

export interface ReturnLogisticsPayload {
  logisticsCompany: string
  logisticsNo: string
}

export interface ReshipAfterSalePayload {
  exchangeSkuId: number
  quantity: number
  logisticsCompany: string
  logisticsNo: string
}
