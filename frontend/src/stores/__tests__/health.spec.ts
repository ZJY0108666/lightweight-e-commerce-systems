import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import type { HealthProfile } from '../../types'

const mockFetchHealthProfile = vi.hoisted(() => vi.fn())

vi.mock('../../api/health', () => ({
  fetchHealthProfile: mockFetchHealthProfile,
  saveHealthProfile: vi.fn(),
}))

vi.mock('../../api/auth', () => ({
  loginApi: vi.fn(),
  logoutApi: vi.fn(),
  meApi: vi.fn(),
  registerApi: vi.fn(),
}))

import { useAuthStore } from '../auth'
import { useHealthStore } from '../health'

function makeProfile(goal: HealthProfile['goal'], allergens: string[]): HealthProfile {
  return {
    configured: true,
    heightCm: 170,
    weightKg: 60,
    goal,
    goalLabel: '目标',
    allergens,
    dietTags: [],
    bmi: 20.8,
    bmiLabel: '正常',
    dailyCalorieTarget: 1700,
    mealCalorieTarget: 550,
    dailyProteinTargetGrams: 100,
    mealProteinTargetGrams: 32,
    updatedAt: null,
  }
}

describe('useHealthStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('caches per consumer userId and reloads when switching consumer accounts', async () => {
    const auth = useAuthStore()
    const health = useHealthStore()

    auth.user = {
      id: 1,
      username: 'consumer1',
      nickname: '用户一',
      role: 'CONSUMER',
      roleLabel: '消费者',
      shopId: null,
    }
    const p1 = makeProfile('FAT_LOSS', ['坚果'])
    const p2 = makeProfile('MUSCLE_GAIN', ['甲壳类'])
    mockFetchHealthProfile.mockResolvedValueOnce(p1).mockResolvedValueOnce(p2)

    await health.ensureLoaded()
    await health.ensureLoaded()
    expect(mockFetchHealthProfile).toHaveBeenCalledTimes(1)
    expect(health.profile?.allergens).toEqual(['坚果'])

    // Direct account switch without calling clear()
    auth.user = {
      id: 2,
      username: 'consumer2',
      nickname: '用户二',
      role: 'CONSUMER',
      roleLabel: '消费者',
      shopId: null,
    }
    await health.ensureLoaded()
    expect(mockFetchHealthProfile).toHaveBeenCalledTimes(2)
    expect(health.profile?.goal).toBe('MUSCLE_GAIN')
    expect(health.profile?.allergens).toEqual(['甲壳类'])

    // Role switch to merchant clears cache
    auth.user = {
      id: 3,
      username: 'merchant',
      nickname: '商家',
      role: 'MERCHANT',
      roleLabel: '商家',
      shopId: 1,
    }
    await health.ensureLoaded()
    expect(health.profile).toBeNull()
    expect(health.loaded).toBe(false)
    expect(health.loadedUserId).toBeNull()
  })
})
