import type { HealthProfile } from '../types'

export interface DishHealthInput {
  title?: string | null
  subtitle?: string | null
  calories?: number | null
  proteinGrams?: number | null
  goalTags?: string | null
  allergens?: string | null
}

export interface HealthMatchResult {
  matchedGoal: boolean
  matchedAllergens: string[]
}

const ALLERGEN_SYNONYMS: Record<string, string[]> = {
  甲壳类: ['甲壳', '虾', '蟹', '贝'],
  乳制品: ['乳', '奶', '芝士', '奶酪', '酸奶', '黄油'],
  坚果: ['坚果', '杏仁', '核桃', '花生', '腰果', '榛子', '松子'],
  麸质: ['麸质', '小麦', '全麦', '燕麦', '意面', '面包', '面'],
  大豆: ['大豆', '黄豆', '豆', '豆腐', '毛豆', '豆乳'],
  蛋: ['蛋', '鸡蛋', '蛋白', '蛋黄'],
}

function splitTagList(raw: string | null | undefined): string[] {
  if (!raw) return []
  return raw
    .split(/[,，、;\s]+/)
    .map((item) => item.trim())
    .filter(Boolean)
}

export function matchDishHealth(
  dish: DishHealthInput,
  profile: HealthProfile | null | undefined,
): HealthMatchResult {
  if (!profile || !profile.configured) {
    return { matchedGoal: false, matchedAllergens: [] }
  }

  const matchedAllergens: string[] = []
  const userAllergens = (profile.allergens ?? []).map((item) => item.trim()).filter(Boolean)
  const allergenField = (dish.allergens ?? '').toLowerCase()
  const titleText = `${dish.title ?? ''} ${dish.subtitle ?? ''}`.toLowerCase()

  for (const allergen of userAllergens) {
    const lower = allergen.toLowerCase()
    const keywords = [lower, ...(ALLERGEN_SYNONYMS[allergen] ?? [])]
    const hitField = keywords.some((kw) => allergenField.includes(kw))
    const hitText = keywords.some((kw) => titleText.includes(kw))
    if (hitField || hitText) {
      matchedAllergens.push(allergen)
    }
  }

  let matchedGoal = false
  const dishGoals = splitTagList(dish.goalTags).map((item) => item.toUpperCase())
  if (profile.goal && dishGoals.includes(profile.goal.toUpperCase())) {
    matchedGoal = true
  } else if (profile.mealCalorieTarget && dish.calories && dish.calories > 0) {
    const cal = dish.calories
    const target = profile.mealCalorieTarget
    const protein = dish.proteinGrams ?? 0
    if (profile.goal === 'FAT_LOSS' || profile.goal === 'SUGAR_CONTROL') {
      matchedGoal = cal <= target * 1.1 && (cal <= target * 0.9 || protein >= 20)
    } else if (profile.goal === 'MUSCLE_GAIN') {
      matchedGoal = protein >= 25 || (cal >= target * 0.8 && cal <= target * 1.2)
    } else {
      matchedGoal = cal >= target * 0.78 && cal <= target * 1.18
    }
  }

  return { matchedGoal, matchedAllergens }
}
