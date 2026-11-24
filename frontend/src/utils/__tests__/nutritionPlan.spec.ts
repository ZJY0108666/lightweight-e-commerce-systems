import { describe, expect, it } from 'vitest'
import type { NutritionPlanDay, NutritionPlanDish } from '../../types'
import { defaultSelectedDates, planTotalCents } from '../nutritionPlan'

function dish(spuId: number, priceCents: number): NutritionPlanDish {
  return {
    spuId,
    title: `菜品 ${spuId}`,
    subtitle: null,
    mainImage: '/products/quinoa-bowl.svg',
    priceCents,
    calories: 500,
    proteinGrams: 30,
    carbsGrams: 50,
    fatGrams: 15,
    dietTags: 'HIGH_PROTEIN',
    goalTags: 'BALANCED',
    allergens: [],
    reason: '高蛋白',
  }
}

function day(
  date: string,
  weekday: string,
  selected: NutritionPlanDish | null,
): NutritionPlanDay {
  return { date, weekday, menuPublished: true, selected, alternatives: [], note: null }
}

const days: NutritionPlanDay[] = [
  day('2026-11-24', 'TUE', dish(1, 3200)),
  day('2026-11-25', 'WED', dish(2, 3800)),
  day('2026-11-27', 'FRI', dish(3, 3000)),
  day('2026-11-28', 'SAT', dish(4, 2600)),
  day('2026-11-29', 'SUN', null),
]

describe('nutrition plan helpers', () => {
  it('selects weekdays that have a dish by default', () => {
    expect(defaultSelectedDates(days)).toEqual([
      '2026-11-24',
      '2026-11-25',
      '2026-11-27',
    ])
  })

  it('calculates the weekly estimate only for selected days', () => {
    expect(planTotalCents(days, ['2026-11-24', '2026-11-27'], 1)).toBe(6200)
    expect(planTotalCents(days, ['2026-11-24', '2026-11-27'], 2)).toBe(12400)
    expect(planTotalCents(days, ['2026-11-28'], 1)).toBe(2600)
    expect(planTotalCents(days, ['2026-11-29'], 1)).toBe(0)
  })
})
