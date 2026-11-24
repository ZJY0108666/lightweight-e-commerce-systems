import type { NutritionPlanDay } from '../types'

const DEFAULT_WEEKDAYS = ['MON', 'TUE', 'WED', 'THU', 'FRI']

export function defaultSelectedDates(days: NutritionPlanDay[]): string[] {
  return days
    .filter((day) => day.selected && DEFAULT_WEEKDAYS.includes(day.weekday))
    .map((day) => day.date)
}

export function planTotalCents(
  days: NutritionPlanDay[],
  selectedDates: string[],
  quantity: number,
): number {
  const selected = new Set(selectedDates)
  const perWeek = days.reduce((sum, day) => {
    if (!selected.has(day.date) || !day.selected) {
      return sum
    }
    return sum + day.selected.priceCents
  }, 0)
  return perWeek * Math.max(1, quantity)
}
