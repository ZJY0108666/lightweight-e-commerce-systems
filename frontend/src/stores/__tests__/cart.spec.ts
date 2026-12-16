import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'

const mockFetchCartCount = vi.hoisted(() => vi.fn())

vi.mock('../../api/cart', () => ({
  fetchCartCount: mockFetchCartCount,
}))

vi.mock('../../api/auth', () => ({
  loginApi: vi.fn(),
  logoutApi: vi.fn(),
  meApi: vi.fn(),
  registerApi: vi.fn(),
}))

import { useAuthStore } from '../auth'
import { useCartStore } from '../cart'

describe('useCartStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('loads cart count for authenticated CONSUMER and supports clear()', async () => {
    const auth = useAuthStore()
    auth.user = {
      id: 1,
      username: 'consumer',
      nickname: '小达',
      role: 'CONSUMER',
      roleLabel: '消费者',
      shopId: null,
    }
    mockFetchCartCount.mockResolvedValueOnce(4)
    const cart = useCartStore()

    await cart.refresh()
    expect(mockFetchCartCount).toHaveBeenCalledTimes(1)
    expect(cart.count).toBe(4)

    cart.clear()
    expect(cart.count).toBe(0)
  })

  it('resets count to 0 without calling API for guests or non-consumer roles', async () => {
    const auth = useAuthStore()
    const cart = useCartStore()
    cart.count = 5

    await cart.refresh()
    expect(cart.count).toBe(0)
    expect(mockFetchCartCount).not.toHaveBeenCalled()

    cart.count = 3
    auth.user = {
      id: 2,
      username: 'merchant',
      nickname: '商家',
      role: 'MERCHANT',
      roleLabel: '商家',
      shopId: 1,
    }
    await cart.refresh()
    expect(cart.count).toBe(0)
    expect(mockFetchCartCount).not.toHaveBeenCalled()
  })

  it('resets count to 0 if fetchCartCount rejects', async () => {
    const auth = useAuthStore()
    auth.user = {
      id: 1,
      username: 'consumer',
      nickname: '小达',
      role: 'CONSUMER',
      roleLabel: '消费者',
      shopId: null,
    }
    const cart = useCartStore()
    cart.count = 2
    mockFetchCartCount.mockRejectedValueOnce(new Error('timeout'))

    await cart.refresh()
    expect(cart.count).toBe(0)
  })
})
