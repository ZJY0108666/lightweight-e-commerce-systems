import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import type { AuthUser } from '../../types'

const mockAuthApi = vi.hoisted(() => ({
  loginApi: vi.fn(),
  logoutApi: vi.fn(),
  meApi: vi.fn(),
  registerApi: vi.fn(),
}))

vi.mock('../../api/auth', () => mockAuthApi)

import { useAuthStore } from '../auth'

const consumerUser: AuthUser = {
  id: 1,
  username: 'consumer',
  nickname: '小达',
  role: 'CONSUMER',
  roleLabel: '消费者',
  shopId: null,
}

describe('useAuthStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('restores session once and skips duplicate calls after initialized', async () => {
    mockAuthApi.meApi.mockResolvedValueOnce(consumerUser)
    const store = useAuthStore()

    await store.restore()
    await store.restore()

    expect(mockAuthApi.meApi).toHaveBeenCalledTimes(1)
    expect(store.user).toEqual(consumerUser)
    expect(store.initialized).toBe(true)
    expect(store.homePath).toBe('/shops')
  })

  it('sets user to null when restore fails', async () => {
    mockAuthApi.meApi.mockRejectedValueOnce(new Error('401'))
    const store = useAuthStore()

    await store.restore()

    expect(store.user).toBeNull()
    expect(store.initialized).toBe(true)
    expect(store.homePath).toBe('/login')
  })

  it('logs in, updates nickname, and clears user on logout even if API throws', async () => {
    mockAuthApi.loginApi.mockResolvedValueOnce(consumerUser)
    mockAuthApi.logoutApi.mockRejectedValueOnce(new Error('network'))
    const store = useAuthStore()

    await store.login('consumer', 'Consumer@123')
    expect(store.user?.username).toBe('consumer')

    store.syncNickname('新昵称')
    expect(store.user?.nickname).toBe('新昵称')

    await store.logout()
    expect(store.user).toBeNull()
    expect(store.initialized).toBe(true)
  })
})
