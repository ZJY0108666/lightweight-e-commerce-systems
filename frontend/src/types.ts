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

export interface HealthInfo {
  status: string
  app: string
  time: string
}
