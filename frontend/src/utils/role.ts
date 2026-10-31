import type { Role } from '../types'

export function homeFor(role: Role): string {
  switch (role) {
    case 'CONSUMER':
      return '/shop'
    case 'MERCHANT':
      return '/merchant/overview'
    case 'ADMIN':
      return '/admin'
    default:
      return '/login'
  }
}
