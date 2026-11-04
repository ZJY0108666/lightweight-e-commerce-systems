import { describe, expect, it } from 'vitest'
import { homeFor } from '../role'

describe('homeFor', () => {
  it('routes consumers to the shop', () => {
    expect(homeFor('CONSUMER')).toBe('/shops')
  })

  it('routes merchants to the overview workbench', () => {
    expect(homeFor('MERCHANT')).toBe('/merchant/overview')
  })

  it('routes admins to the admin home', () => {
    expect(homeFor('ADMIN')).toBe('/admin')
  })

  it('falls back to login for unknown roles', () => {
    expect(homeFor('UNKNOWN' as never)).toBe('/login')
  })
})
