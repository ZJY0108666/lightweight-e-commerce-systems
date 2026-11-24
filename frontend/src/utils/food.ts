export interface FoodTagOption {
  value: string
  label: string
}

export const goalOptions: FoodTagOption[] = [
  { value: 'FAT_LOSS', label: '减脂' },
  { value: 'MUSCLE_GAIN', label: '增肌' },
  { value: 'SUGAR_CONTROL', label: '控糖' },
  { value: 'BALANCED', label: '均衡' },
]

export const dietOptions: FoodTagOption[] = [
  { value: 'HIGH_PROTEIN', label: '高蛋白' },
  { value: 'LOW_CALORIE', label: '低卡' },
  { value: 'VEGETARIAN', label: '素食' },
  { value: 'GLUTEN_FREE', label: '无麸质' },
  { value: 'DAIRY_FREE', label: '无乳制品' },
]

export function splitTags(value: string | null | undefined): string[] {
  if (!value) return []
  return value
    .split(',')
    .map((tag) => tag.trim().toUpperCase())
    .filter(Boolean)
}

export function tagLabels(value: string | null | undefined, options: FoodTagOption[]): string[] {
  const labels = new Map(options.map((option) => [option.value, option.label]))
  return splitTags(value).map((tag) => labels.get(tag) ?? tag)
}

export function goalLabels(value: string | null | undefined): string[] {
  return tagLabels(value, goalOptions)
}

export function dietLabels(value: string | null | undefined): string[] {
  return tagLabels(value, dietOptions)
}
