import { describe, expect, it } from 'vitest'
import type { HealthProfile } from '../types'
import { matchDishHealth } from './healthMatch'

function makeProfile(overrides: Partial<HealthProfile> = {}): HealthProfile {
  return {
    configured: true,
    heightCm: 172,
    weightKg: 66,
    goal: 'FAT_LOSS',
    goalLabel: '减脂',
    allergens: ['甲壳类', '坚果'],
    dietTags: [],
    bmi: 22.3,
    bmiLabel: '正常',
    dailyCalorieTarget: 1700,
    mealCalorieTarget: 520,
    dailyProteinTargetGrams: 110,
    mealProteinTargetGrams: 35,
    updatedAt: null,
    ...overrides,
  }
}

describe('matchDishHealth', () => {
  it('returns empty matches when profile is null or unconfigured', () => {
    const dish = {
      title: '鲜虾藜麦碗',
      calories: 420,
      proteinGrams: 28,
      goalTags: 'FAT_LOSS',
      allergens: '甲壳类',
    }

    expect(matchDishHealth(dish, null)).toEqual({ matchedGoal: false, matchedAllergens: [] })
    expect(matchDishHealth(dish, makeProfile({ configured: false }))).toEqual({
      matchedGoal: false,
      matchedAllergens: [],
    })
  })

  it('matches goal via goalTags CSV and falls back to calorie/protein fit', () => {
    const profile = makeProfile({ goal: 'FAT_LOSS', mealCalorieTarget: 500 })

    expect(
      matchDishHealth(
        { title: '烤鸡胸碗', goalTags: 'BALANCED, FAT_LOSS', calories: 600, proteinGrams: 30 },
        profile,
      ).matchedGoal,
    ).toBe(true)

    expect(
      matchDishHealth(
        { title: '清煎三文鱼配菜', goalTags: null, calories: 440, proteinGrams: 26 },
        profile,
      ).matchedGoal,
    ).toBe(true)

    expect(
      matchDishHealth(
        { title: '芝士焗意面', goalTags: 'MUSCLE_GAIN', calories: 780, proteinGrams: 18 },
        profile,
      ).matchedGoal,
    ).toBe(false)
  })

  it('detects allergens from both allergens field and title/subtitle synonyms', () => {
    const profile = makeProfile({ allergens: ['甲壳类', '坚果', '乳制品'] })

    const result = matchDishHealth(
      {
        title: '鲜虾牛油果温沙拉',
        subtitle: '配酥脆腰果碎与香浓酸奶酱',
        allergens: null,
      },
      profile,
    )

    expect(result.matchedAllergens).toEqual(['甲壳类', '坚果', '乳制品'])

    const directHit = matchDishHealth(
      {
        title: '经典轻食盒',
        subtitle: '厨师特制',
        allergens: '坚果, 芝麻',
      },
      profile,
    )

    expect(directHit.matchedAllergens).toEqual(['坚果'])
  })
})
