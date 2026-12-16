import { describe, expect, it } from 'vitest'
import { safeRedirect } from '../redirect'

describe('safeRedirect', () => {
  it('allows normal relative paths inside the app', () => {
    expect(safeRedirect('/shop/orders', '/shops')).toBe('/shop/orders')
    expect(safeRedirect('/shops/1/menu?date=2026-12-16', '/shops')).toBe('/shops/1/menu?date=2026-12-16')
    expect(safeRedirect('  /merchant/orders  ', '/shops')).toBe('/merchant/orders')
  })

  it('rejects external URLs, protocol-relative URLs, backslashes, and login loops', () => {
    expect(safeRedirect('https://evil.example/phish', '/shops')).toBe('/shops')
    expect(safeRedirect('//evil.example/phish', '/shops')).toBe('/shops')
    expect(safeRedirect('/\\evil.example', '/shops')).toBe('/shops')
    expect(safeRedirect('/login', '/shops')).toBe('/shops')
    expect(safeRedirect('/login?redirect=/shops', '/shops')).toBe('/shops')
    expect(safeRedirect('/shops\nEvil', '/shops')).toBe('/shops')
    expect(safeRedirect(undefined, '/shops')).toBe('/shops')
    expect(safeRedirect(123, '/shops')).toBe('/shops')
  })
})
