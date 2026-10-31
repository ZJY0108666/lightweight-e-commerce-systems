import { describe, expect, it } from 'vitest'
import { dietLabels, goalLabels, splitTags } from '../food'

describe('food tags', () => {
  it('normalizes comma separated tags', () => {
    expect(splitTags('fat_loss, muscle_gain,')).toEqual(['FAT_LOSS', 'MUSCLE_GAIN'])
  })

  it('returns an empty list for empty values', () => {
    expect(splitTags(null)).toEqual([])
    expect(splitTags('')).toEqual([])
  })

  it('maps goal codes to labels', () => {
    expect(goalLabels('FAT_LOSS,BALANCED')).toEqual(['减脂', '均衡'])
  })

  it('maps diet codes to labels', () => {
    expect(dietLabels('HIGH_PROTEIN,VEGETARIAN')).toEqual(['高蛋白', '素食'])
  })
})
