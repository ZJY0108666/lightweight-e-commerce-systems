import { describe, expect, it } from 'vitest'
import { weekdayLabels } from '../weekday'

describe('weekdayLabels', () => {
  it('renders weekday labels in order', () => {
    expect(weekdayLabels(['MON', 'WED', 'FRI'])).toBe('周一、周三、周五')
  })

  it('keeps unknown codes visible', () => {
    expect(weekdayLabels(['MON', 'HOLIDAY'])).toBe('周一、HOLIDAY')
  })
})
