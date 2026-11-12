import { chromium } from 'playwright-core'
import { mkdir } from 'node:fs/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

// 注意：本脚本会创建一笔演示订单、保存健康档案并提交一条带图评价，请只在演示库运行。
const here = path.dirname(fileURLToPath(import.meta.url))
const projectRoot = path.resolve(here, '..', '..')
const outDir = path.join(projectRoot, 'docs', 'm10')
const baseUrl = process.env.EC_BASE_URL ?? 'http://127.0.0.1:5173'
const channel = process.env.EC_CHANNEL ?? 'msedge'
await mkdir(outDir, { recursive: true })

const browser = await chromium.launch({ channel, headless: true })
const errors = []
const results = []

async function login(page, username, password) {
  await page.goto(`${baseUrl}/login`)
  const inputs = page.locator('input.el-input__inner')
  await inputs.nth(0).fill(username)
  await inputs.nth(1).fill(password)
  await page.locator('button[type="submit"]').click()
  await page.waitForURL((url) => !url.pathname.startsWith('/login'), { timeout: 10000 })
}

async function api(page, url, options = {}) {
  return page.evaluate(async ({ url, options }) => {
    const response = await fetch(`/api${url}`, {
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      ...options,
    })
    const body = await response.json()
    if (!response.ok || body.code !== 0) {
      throw new Error(body.message || `HTTP ${response.status}`)
    }
    return body.data
  }, { url, options })
}

function watchErrors(page, role) {
  page.on('pageerror', (error) => errors.push(`[${role}] pageerror ${error.message}`))
  page.on('response', (response) => {
    if (response.status() < 400) return
    const url = response.url()
    if (response.status() === 401 && url.includes('/api/auth/me')) return
    if (response.status() === 404 && url.includes('/api/after-sales/by-order/')) return
    errors.push(`[${role}] HTTP ${response.status()} ${url}`)
  })
}

const consumerContext = await browser.newContext({ viewport: { width: 1366, height: 900 } })
const consumer = await consumerContext.newPage()
watchErrors(consumer, 'consumer')
await login(consumer, 'consumer', 'Consumer@123')

const merchantContext = await browser.newContext({ viewport: { width: 1366, height: 900 } })
const merchant = await merchantContext.newPage()
watchErrors(merchant, 'merchant')
await login(merchant, 'merchant', 'Merchant@123')

// ---------- 准备一笔已完成订单，用于评价晒图 ----------
const addresses = await api(consumer, '/addresses')
let addressId = addresses[0]?.id
if (!addressId) {
  const created = await api(consumer, '/addresses', {
    method: 'POST',
    body: JSON.stringify({
      receiver: '小达',
      phone: '13800001234',
      addressLine: '上海市徐汇区漕溪北路 88 号 6 楼 601',
      isDefault: true,
    }),
  })
  addressId = created.id
}
const product = await api(consumer, '/products/1')
const sku = product.skus.find((item) => item.stock > 0)
if (!sku) throw new Error('商品 1 无可售 SKU')
const tag = Date.now()
const order = await api(consumer, '/orders', {
  method: 'POST',
  body: JSON.stringify({
    addressId,
    items: [{ skuId: sku.id, quantity: 1 }],
    clientRequestId: `m10-smoke-${tag}`,
  }),
})
await api(consumer, `/orders/${order.orderNo}/pay`, {
  method: 'POST',
  body: JSON.stringify({ result: 'SUCCESS' }),
})
await api(merchant, `/merchant/orders/${order.orderNo}/ship`, {
  method: 'POST',
  body: JSON.stringify({ logisticsCompany: 'SF Express', logisticsNo: `SF-M10-${tag}` }),
})
await api(consumer, `/orders/${order.orderNo}/confirm`, {
  method: 'POST',
  body: JSON.stringify({}),
})
results.push(`order ${order.orderNo} completed`)

// ---------- 健康档案 ----------
// 先通过接口准备一份档案，保证脚本可在全新数据库上重复运行。
await api(consumer, '/health-profile', {
  method: 'PUT',
  body: JSON.stringify({
    heightCm: 178,
    weightKg: 72,
    goal: 'FAT_LOSS',
    allergens: [],
    dietTags: ['HIGH_PROTEIN'],
  }),
})
await consumer.goto(`${baseUrl}/shop/profile?tab=health`)
await consumer.getByRole('heading', { name: '健康档案' }).waitFor({ timeout: 10000 })
await consumer.locator('.health-summary .bmi-ring').waitFor({ timeout: 10000 })
const eggCheckbox = consumer.locator('label.el-checkbox').filter({ hasText: /^蛋\s*$/ })
if ((await eggCheckbox.count()) === 0) throw new Error('未找到“蛋”过敏原复选框')
const eggChecked = await eggCheckbox.evaluate((el) => el.classList.contains('is-checked'))
if (!eggChecked) await eggCheckbox.click()
await consumer.getByRole('button', { name: '保存健康档案' }).click()
await consumer.locator('.el-message--success').waitFor({ timeout: 10000 })
const bmiText = await consumer.locator('.bmi-ring strong').innerText()
results.push(`health profile saved, BMI ${bmiText}`)
await consumer.screenshot({ path: path.join(outDir, 'm10-health-profile.png'), fullPage: true })

// ---------- AI 营养师 ----------
await consumer.goto(`${baseUrl}/shops/1/menu`)
await consumer.getByRole('heading', { name: '今日菜单' }).waitFor({ timeout: 10000 })
const recommendationResponse = consumer.waitForResponse(
  (response) =>
    response.url().includes('/api/ai/nutritionist') && response.request().method() === 'POST',
  { timeout: 20000 },
)
await consumer.getByRole('button', { name: /AI 营养师/ }).click()
await recommendationResponse
const dialog = consumer.locator('.el-dialog').filter({ hasText: 'AI 营养师' })
await dialog.locator('.nutrition-item').first().waitFor({ timeout: 10000 })
const dialogText = await dialog.innerText()
if (dialogText.includes('香煎鸡胸藜麦碗')) {
  throw new Error('AI 营养师推荐了含蛋菜品，过敏原过滤失败')
}
await dialog.screenshot({ path: path.join(outDir, 'm10-nutritionist.png') })
await dialog.getByRole('button', { name: '加购' }).first().click()
await consumer.locator('.el-message--success').waitFor({ timeout: 10000 })
await dialog.locator('input.el-input__inner').fill('下午想加一杯饮品，有推荐吗？')
const secondResponse = consumer.waitForResponse(
  (response) =>
    response.url().includes('/api/ai/nutritionist') && response.request().method() === 'POST',
  { timeout: 20000 },
)
await dialog.getByRole('button', { name: '重新推荐' }).click()
await secondResponse
results.push('nutritionist recommended items and rejected egg dish')
await consumer.keyboard.press('Escape')
await dialog.waitFor({ state: 'hidden', timeout: 10000 })

// ---------- 评价晒图 ----------
const photoPath = path.join(here, '..', 'public', 'icons', 'icon-192.png')
await consumer.goto(`${baseUrl}/shop/orders/${order.orderNo}`)
await consumer.getByRole('heading', { name: '订单详情' }).waitFor({ timeout: 10000 })
await consumer.getByRole('button', { name: '评价商品' }).click()
const reviewDialog = consumer.locator('.el-dialog').filter({ hasText: '评价商品' })
await reviewDialog.waitFor({ timeout: 10000 })
await reviewDialog.locator('textarea').fill('藜麦碗分量足，鸡胸肉很嫩，晒图记录一下。')
await reviewDialog.locator('input.photo-input').setInputFiles(photoPath)
await reviewDialog.locator('.photo-item img').waitFor({ timeout: 15000 })
await reviewDialog.getByRole('button', { name: '发布评价' }).click()
await reviewDialog.waitFor({ state: 'hidden', timeout: 15000 })
await consumer.locator('.own-review .review-image').first().waitFor({ timeout: 15000 })
await consumer.screenshot({ path: path.join(outDir, 'm10-order-review.png'), fullPage: true })
results.push('review submitted with photo')

await consumer.goto(`${baseUrl}/shops/1/products/1`)
await consumer.locator('.review-card .review-image').first().waitFor({ timeout: 15000 })
await consumer.screenshot({ path: path.join(outDir, 'm10-product-review.png'), fullPage: true })
results.push('product page shows buyer photo')

await merchant.goto(`${baseUrl}/merchant/reviews`)
await merchant.locator('.review-card .review-image').first().waitFor({ timeout: 15000 })
await merchant.screenshot({ path: path.join(outDir, 'm10-merchant-review.png'), fullPage: true })
results.push('merchant review page shows buyer photo')

await browser.close()

console.log(results.join('\n'))
if (errors.length) {
  console.error(`console errors (${errors.length}):`)
  for (const error of errors) console.error(`  ${error}`)
  process.exitCode = 1
} else {
  console.log('no console errors')
}
