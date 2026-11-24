import type { MerchantPrepSummary } from '../types'

export function formatQuantity(value: number): string {
  if (!Number.isFinite(value)) return ''
  return String(Number(value.toFixed(3)))
}

export function formatCsvDateTime(value: string | null): string {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  const pad = (part: number) => String(part).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} `
    + `${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export function escapeCsv(value: string | number): string {
  const text = String(value)
  return /[",\n\r]/.test(text) ? `"${text.replace(/"/g, '""')}"` : text
}

export function buildPrepCsv(summary: MerchantPrepSummary): string {
  const locked = summary.lockedSnapshot
  const items = locked ? locked.items : summary.items
  const purchaseLines = locked ? locked.purchaseLines : summary.purchaseLines
  const purchaseCustomized = locked ? false : summary.purchaseCustomized
  const purchaseNote = locked ? locked.purchaseNote : summary.purchaseNote

  const rows: Array<Array<string | number>> = [
    [locked ? '备餐单（锁定版）' : '备餐单', summary.date],
    ['店铺', summary.shopName],
    ['生成时间', formatCsvDateTime(summary.generatedAt)],
    ['截单时间', summary.cutoffAt ? formatCsvDateTime(summary.cutoffAt) : '未发布菜单'],
    ['预计备餐', `${locked ? locked.totalPortions : summary.totalPortions} 份`],
  ]
  if (locked) {
    rows.push(
      ['状态', `已锁定 ${formatCsvDateTime(locked.lockedAt)}`],
      ['锁定人', locked.lockedByName ?? ''],
    )
  }
  rows.push([], ['商品', '已售', '订阅', '合计', '自提时段', '配方'])

  for (const item of items) {
    const slots = 'slotsText' in item
      ? (item.slotsText ?? '')
      : item.slots.map((slot) => `${slot.slot}×${slot.portions}`).join(' / ')
    const recipe = 'recipeCount' in item
      ? (item.recipeCount > 0 ? `${item.recipeCount} 项` : '缺配方')
      : '—'
    rows.push([
      item.title,
      item.soldCount,
      item.subscriptionPortions,
      item.totalPortions,
      slots,
      recipe,
    ])
  }

  rows.push(
    [],
    [locked ? '采购单（锁定版）' : purchaseCustomized ? '采购单（商家调整）' : '采购单'],
  )
  if (purchaseNote) {
    rows.push(['备注', purchaseNote])
  }
  rows.push(['原料', '用量', '单位'])
  for (const line of purchaseLines) {
    rows.push([line.name, formatQuantity(line.quantity), line.unit])
  }
  if (locked) {
    rows.push(['说明', '锁定版，之后变动不改变本单'])
  } else if (purchaseCustomized) {
    rows.push(['说明', '系统建议仅供参考，最终采购量以商家版本为准'])
  }

  if (!locked && summary.missingRecipes.length > 0) {
    rows.push([], ['缺配方商品'])
    for (const missing of summary.missingRecipes) {
      rows.push([missing.title, `${missing.totalPortions} 份`])
    }
  }

  return rows.map((row) => row.map(escapeCsv).join(',')).join('\r\n')
}

export function prepCsvFileName(date: string): string {
  return `备餐单_${date}.csv`
}

export function downloadCsv(fileName: string, csv: string): void {
  const blob = new Blob([String.fromCharCode(0xfeff) + csv], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}
