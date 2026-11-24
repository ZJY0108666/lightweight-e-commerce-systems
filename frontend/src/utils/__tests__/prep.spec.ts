import { describe, expect, it } from 'vitest'
import type { MerchantPrepSummary } from '../../types'
import {
  buildPrepCsv,
  escapeCsv,
  formatCsvDateTime,
  formatQuantity,
  prepCsvFileName,
} from '../prep'

const summary: MerchantPrepSummary = {
  date: '2026-11-25',
  shopName: '轻食小铺',
  generatedAt: '2026-11-24T20:30:00',
  published: true,
  cutoffAt: '2026-11-25T11:30:00',
  cutoffPassed: false,
  subscriptionPortions: 2,
  soldCount: 1,
  totalPortions: 3,
  slots: [{ slot: '12:00-12:30', portions: 2 }],
  items: [
    {
      spuId: 1,
      title: '香煎鸡胸藜麦碗',
      mainImage: '/products/quinoa-bowl.svg',
      onMenu: true,
      quota: 30,
      soldCount: 1,
      subscriptionPortions: 2,
      totalPortions: 3,
      slots: [{ slot: '12:00-12:30', portions: 2 }],
      recipeCount: 2,
    },
  ],
  suggestedPurchaseLines: [
    { name: '鸡胸肉', unit: 'kg', quantity: 0.45 },
    { name: '藜麦', unit: 'kg', quantity: 0.24 },
  ],
  purchaseLines: [
    { name: '鸡胸肉', unit: 'kg', quantity: 0.45 },
    { name: '藜麦', unit: 'kg', quantity: 0.24 },
  ],
  purchaseCustomized: false,
  purchaseNote: null,
  lockedSnapshot: null,
  missingRecipes: [{ spuId: 2, title: '牛油果鲜虾沙拉', totalPortions: 1 }],
}

describe('prep csv', () => {
  it('escapes commas, quotes and newlines', () => {
    expect(escapeCsv('a,b')).toBe('"a,b"')
    expect(escapeCsv('a"b')).toBe('"a""b"')
    expect(escapeCsv('a\nb')).toBe('"a\nb"')
    expect(escapeCsv(3)).toBe('3')
  })

  it('formats quantities without trailing zeros', () => {
    expect(formatQuantity(0.3)).toBe('0.3')
    expect(formatQuantity(0.45)).toBe('0.45')
    expect(formatQuantity(2)).toBe('2')
  })

  it('formats ISO timestamps for the kitchen sheet', () => {
    expect(formatCsvDateTime('2026-11-25T11:30:00')).toBe('2026-11-25 11:30')
    expect(formatCsvDateTime(null)).toBe('')
  })

  it('builds prep, purchase and missing-recipe sections', () => {
    const csv = buildPrepCsv(summary)
    expect(csv).toContain('备餐单,2026-11-25')
    expect(csv).toContain('店铺,轻食小铺')
    expect(csv).toContain('生成时间,2026-11-24 20:30')
    expect(csv).toContain('截单时间,2026-11-25 11:30')
    expect(csv).toContain('香煎鸡胸藜麦碗,1,2,3,12:00-12:30×2,2 项')
    expect(csv).toContain('采购单')
    expect(csv).toContain('鸡胸肉,0.45,kg')
    expect(csv).toContain('缺配方商品')
    expect(csv).toContain('牛油果鲜虾沙拉,1 份')
  })

  it('marks a merchant-adjusted purchase list and includes its note', () => {
    const csv = buildPrepCsv({
      ...summary,
      purchaseCustomized: true,
      purchaseNote: '周五加量',
      purchaseLines: [{ name: '鸡胸肉', unit: 'kg', quantity: 0.5 }],
    })
    expect(csv).toContain('采购单（商家调整）')
    expect(csv).toContain('备注,周五加量')
    expect(csv).toContain('鸡胸肉,0.5,kg')
    expect(csv).toContain('系统建议仅供参考')
  })

  it('uses the locked snapshot for the kitchen csv', () => {
    const csv = buildPrepCsv({
      ...summary,
      lockedSnapshot: {
        id: 7,
        lockedAt: '2026-11-25T11:30:00',
        lockedByName: '轻食小铺',
        cutoffAt: '2026-11-25T11:30:00',
        subscriptionPortions: 1,
        soldCount: 0,
        totalPortions: 1,
        purchaseNote: '锁定备注',
        items: [{
          spuId: 1,
          title: '香煎鸡胸藜麦碗',
          mainImage: '',
          onMenu: true,
          soldCount: 0,
          subscriptionPortions: 1,
          totalPortions: 1,
          slotsText: '12:00-12:30×1',
        }],
        purchaseLines: [{ name: '鸡胸肉', unit: 'kg', quantity: 0.15 }],
      },
    })
    expect(csv).toContain('备餐单（锁定版）')
    expect(csv).toContain('状态,已锁定 2026-11-25 11:30')
    expect(csv).toContain('锁定人,轻食小铺')
    expect(csv).toContain('12:00-12:30×1')
    expect(csv).toContain('采购单（锁定版）')
    expect(csv).toContain('备注,锁定备注')
    expect(csv).toContain('鸡胸肉,0.15,kg')
    expect(csv).not.toContain('0.45')
    expect(csv).not.toContain('缺配方商品')
  })

  it('names the file with the prep date', () => {
    expect(prepCsvFileName('2026-11-25')).toBe('备餐单_2026-11-25.csv')
  })
})
