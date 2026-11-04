import http from './http'
import type {
  AdminCategory,
  AdminOverview,
  AdminProduct,
  AdminShop,
  AdminUser,
  AdminTrend,
  AfterSale,
  ApiEnvelope,
  LoginAudit,
  OperationLog,
  Order,
  PageResult,
} from '../types'

export async function fetchAdminAccounts(params: {
  role: 'CONSUMER' | 'MERCHANT'
  keyword?: string
  status?: string
  page?: number
  size?: number
}): Promise<PageResult<AdminUser>> {
  const response = await http.get<ApiEnvelope<PageResult<AdminUser>>>('/admin/accounts', {
    params,
  })
  return response.data.data
}

export async function updateAdminUserStatus(
  id: number,
  status: 'ACTIVE' | 'DISABLED',
  reason: string,
): Promise<AdminUser> {
  const response = await http.post<ApiEnvelope<AdminUser>>(`/admin/accounts/${id}/status`, {
    status,
    reason,
  })
  return response.data.data
}

export async function resetAdminUserPassword(
  id: number,
  newPassword: string,
): Promise<AdminUser> {
  const response = await http.post<ApiEnvelope<AdminUser>>(
    `/admin/accounts/${id}/reset-password`,
    { newPassword },
  )
  return response.data.data
}

export async function createMerchantAccount(payload: {
  username: string
  password: string
  nickname: string
  phone?: string
  shopId: number
}): Promise<AdminUser> {
  const response = await http.post<ApiEnvelope<AdminUser>>(
    '/admin/accounts/merchants',
    payload,
  )
  return response.data.data
}

export async function fetchAdminShops(params: {
  status?: string
  keyword?: string
  page?: number
  size?: number
}): Promise<PageResult<AdminShop>> {
  const response = await http.get<ApiEnvelope<PageResult<AdminShop>>>('/admin/shops', { params })
  return response.data.data
}

export async function createAdminShop(payload: {
  name: string
  intro?: string
  contact?: string
  returnAddress?: string
}): Promise<AdminShop> {
  const response = await http.post<ApiEnvelope<AdminShop>>('/admin/shops', payload)
  return response.data.data
}

export async function updateAdminShop(
  id: number,
  payload: { name: string; intro?: string; contact?: string; returnAddress?: string },
): Promise<AdminShop> {
  const response = await http.put<ApiEnvelope<AdminShop>>(`/admin/shops/${id}`, payload)
  return response.data.data
}

export async function updateAdminShopStatus(
  id: number,
  status: 'ACTIVE' | 'DISABLED',
  reason?: string,
): Promise<AdminShop> {
  const response = await http.post<ApiEnvelope<AdminShop>>(`/admin/shops/${id}/status`, {
    status,
    reason,
  })
  return response.data.data
}

export async function fetchAdminCategories(): Promise<AdminCategory[]> {
  const response = await http.get<ApiEnvelope<AdminCategory[]>>('/admin/categories')
  return response.data.data
}

export async function createAdminCategory(payload: {
  name: string
  sortOrder: number
  active: boolean
}): Promise<AdminCategory> {
  const response = await http.post<ApiEnvelope<AdminCategory>>('/admin/categories', payload)
  return response.data.data
}

export async function updateAdminCategory(
  id: number,
  payload: { name: string; sortOrder: number; active: boolean },
): Promise<AdminCategory> {
  const response = await http.put<ApiEnvelope<AdminCategory>>(`/admin/categories/${id}`, payload)
  return response.data.data
}

export async function fetchAdminProducts(params: {
  status?: string
  keyword?: string
  page?: number
  size?: number
}): Promise<PageResult<AdminProduct>> {
  const response = await http.get<ApiEnvelope<PageResult<AdminProduct>>>('/admin/products', {
    params,
  })
  return response.data.data
}

export async function forceOffProduct(id: number, reason: string): Promise<AdminProduct> {
  const response = await http.post<ApiEnvelope<AdminProduct>>(`/admin/products/${id}/force-off`, {
    reason,
  })
  return response.data.data
}

export async function restoreProduct(id: number, reason: string): Promise<AdminProduct> {
  const response = await http.post<ApiEnvelope<AdminProduct>>(`/admin/products/${id}/restore`, {
    reason,
  })
  return response.data.data
}

export async function fetchAdminOrders(params: {
  status?: string
  keyword?: string
  page?: number
  size?: number
}): Promise<PageResult<Order>> {
  const response = await http.get<ApiEnvelope<PageResult<Order>>>('/admin/orders', { params })
  return response.data.data
}

export async function fetchAdminOrder(orderNo: string): Promise<Order> {
  const response = await http.get<ApiEnvelope<Order>>(`/admin/orders/${orderNo}`)
  return response.data.data
}

export async function fetchAdminAfterSales(params: {
  status?: string
  keyword?: string
  page?: number
  size?: number
}): Promise<PageResult<AfterSale>> {
  const response = await http.get<ApiEnvelope<PageResult<AfterSale>>>('/admin/after-sales', {
    params,
  })
  return response.data.data
}

export async function fetchAdminAfterSale(afterSaleNo: string): Promise<AfterSale> {
  const response = await http.get<ApiEnvelope<AfterSale>>(`/admin/after-sales/${afterSaleNo}`)
  return response.data.data
}

export async function fetchAdminOverview(): Promise<AdminOverview> {
  const response = await http.get<ApiEnvelope<AdminOverview>>('/admin/overview')
  return response.data.data
}

export async function fetchOperationLogs(params: {
  action?: string
  from?: string
  to?: string
  page?: number
  size?: number
}): Promise<PageResult<OperationLog>> {
  const response = await http.get<ApiEnvelope<PageResult<OperationLog>>>('/admin/logs', { params })
  return response.data.data
}

export async function exportOperationLogs(params: {
  action?: string
  from?: string
  to?: string
}): Promise<Blob> {
  const response = await http.get('/admin/logs/export', { params, responseType: 'blob' })
  return response.data
}

export async function fetchAdminTrends(params: {
  from?: string
  to?: string
}): Promise<AdminTrend> {
  const response = await http.get<ApiEnvelope<AdminTrend>>('/admin/trends', { params })
  return response.data.data
}

export async function fetchLoginAudits(params: {
  username?: string
  success?: boolean
  from?: string
  to?: string
  page?: number
  size?: number
}): Promise<PageResult<LoginAudit>> {
  const response = await http.get<ApiEnvelope<PageResult<LoginAudit>>>('/admin/login-audits', {
    params,
  })
  return response.data.data
}
