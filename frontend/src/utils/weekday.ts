export const weekdayOptions = [
  { value: 'MON', label: '周一' },
  { value: 'TUE', label: '周二' },
  { value: 'WED', label: '周三' },
  { value: 'THU', label: '周四' },
  { value: 'FRI', label: '周五' },
  { value: 'SAT', label: '周六' },
  { value: 'SUN', label: '周日' },
]

export function weekdayLabels(values: string[]): string {
  const labels = new Map(weekdayOptions.map((option) => [option.value, option.label]))
  return values.map((value) => labels.get(value) ?? value).join('、')
}
