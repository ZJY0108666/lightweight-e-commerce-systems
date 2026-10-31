/**
 * 边界交互校验：用 mock 数据覆盖“当前库里没数据所以看不到”的按钮，
 * 包括：空菜单、待回复评价、低分评价（AI 写回复）、平台隐藏评价、移动端筛选、图标刷新。
 * 用法：node e2e/button-edgecases.mjs
 */
import { chromium } from 'playwright-core'
import { mkdir, writeFile } from 'node:fs/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const here = path.dirname(fileURLToPath(import.meta.url))
const projectRoot = path.resolve(here, '..', '..')
const outDir = path.join(projectRoot, 'docs', 'audit')
const baseUrl = process.env.EC_BASE_URL ?? 'http://127.0.0.1:5173'
const channel = process.env.EC_CHANNEL ?? 'msedge'
await mkdir(outDir, { recursive: true })

const results = []
const browser = await chromium.launch({ channel, headless: true })

const credentials = {
  consumer: ['consumer', 'Consumer@123'],
  merchant: ['merchant', 'Merchant@123'],
  admin: ['admin', 'Admin@123'],
}

async function login(page, role) {
  const [username, password] = credentials[role]
  await page.goto(`${baseUrl}/login`)
  const inputs = page.locator('input.el-input__inner')
  await inputs.nth(0).fill(username)
  await inputs.nth(1).fill(password)
  await page.locator('button[type="submit"]').click()
  await page.waitForURL((url) => !url.pathname.startsWith('/login'), { timeout: 15000 })
  await page.waitForLoadState('networkidle', { timeout: 15000 }).catch(() => {})
}

const envelope = (data) => ({ code: 0, message: 'ok', data })

const fakeReview = {
  id: 991,
  orderItemId: 1,
  orderNo: 'EC202610311929559651',
  spuId: 9,
  spuTitle: '香煎鸡胸藜麦碗',
  skuName: '标准份',
  mainImage: '/products/quinoa-bowl.svg',
  reviewerNickname: '测试顾客',
  rating: 2,
  content: '测试评价：口味偏淡，希望改进。',
  hidden: false,
  hiddenReason: null,
  createdAt: '2026-10-31T19:40:00',
  reply: null,
  reportedByMe: false,
  canReport: true,
  myReportStatus: null,
  myReportStatusLabel: null,
  pendingReportCount: 0,
}

const fakeBrief = {
  date: '2026-10-31',
  todayOrders: 0,
  todayRevenueCents: 0,
  yesterdayOrders: 0,
  yesterdayRevenueCents: 0,
  menuItems: 1,
  soldPortions: 0,
  subscriptionPortions: 0,
  lowStockCount: 0,
  negativeReviews: 1,
  averageRating: 2,
  prepSuggestions: [],
  topItems: [],
  priorityReviews: [
    {
      id: 991,
      spuTitle: '香煎鸡胸藜麦碗',
      rating: 2,
      content: '测试评价：口味偏淡，希望改进。',
      createdAt: '2026-10-31T19:40:00',
    },
  ],
  summary: '测试日简报',
  aiPolished: false,
}

async function record(name, fn) {
  try {
    await fn()
    results.push({ name, status: 'PASS', detail: '' })
    console.log(`OK  ${name}`)
  } catch (error) {
    const detail = String(error?.message ?? error).split('\n')[0].slice(0, 180)
    results.push({ name, status: 'FAIL', detail })
    console.log(`XX  ${name}: ${detail}`)
  }
}

const overlayVisible = () =>
  [...document.querySelectorAll('.el-overlay, .el-dialog, .el-message-box')].some((el) => {
    const rect = el.getBoundingClientRect()
    const style = getComputedStyle(el)
    return rect.width > 0 && rect.height > 0 && style.display !== 'none' && style.visibility !== 'hidden'
  })

async function expectDialog(page) {
  await page.waitForFunction(overlayVisible, { timeout: 4000 })
  if (!(await page.evaluate(overlayVisible))) throw new Error('dialog did not open')
}

async function closeDialog(page) {
  await page.keyboard.press('Escape')
  await page.waitForTimeout(400)
}

// ---------- merchant: 待回复评价 / AI 写回复 / 空菜单刷新 ----------
{
  const context = await browser.newContext({ viewport: { width: 1366, height: 768 } })
  const page = await context.newPage()
  await page.route('**/api/merchant/reviews**', (route) =>
    route.fulfill({ json: envelope({ items: [fakeReview], total: 1, page: 1, size: 10 }) }),
  )
  await page.route('**/api/merchant/ai/daily-brief**', (route) => route.fulfill({ json: envelope(fakeBrief) }))
  await page.route('**/api/merchant/ai/poster**', (route) => route.fulfill({ json: envelope(null) }))
  await page.route('**/api/merchant/ai/review-reply', (route) =>
    route.fulfill({ json: envelope({ reviewId: 991, draft: '感谢反馈，我们会调整口味。', aiPolished: false }) }),
  )
  await login(page, 'merchant')

  await record('merchant /reviews 回复评价按钮可用', async () => {
    await page.goto(`${baseUrl}/merchant/reviews`)
    await page.waitForLoadState('networkidle').catch(() => {})
    const btn = page.getByRole('button', { name: '回复评价' }).first()
    await btn.waitFor({ timeout: 5000 })
    await btn.click()
    await expectDialog(page)
    await closeDialog(page)
  })

  await record('merchant /ai AI 写回复按钮可用', async () => {
    await page.goto(`${baseUrl}/merchant/ai`)
    await page.waitForLoadState('networkidle').catch(() => {})
    const btn = page.getByRole('button', { name: 'AI 写回复' }).first()
    await btn.waitFor({ timeout: 5000 })
    await btn.click()
    await expectDialog(page)
    await page
      .waitForFunction(() => {
        const textarea = document.querySelector('.el-dialog textarea')
        return Boolean(textarea && textarea.value.includes('感谢反馈'))
      }, { timeout: 4000 })
    await closeDialog(page)
  })

  await record('merchant /menu 刷新图标可用', async () => {
    await page.goto(`${baseUrl}/merchant/menu`)
    await page.waitForLoadState('networkidle').catch(() => {})
    const btn = page.getByRole('button', { name: '刷新' }).first()
    await btn.waitFor({ timeout: 5000 })
    const response = page.waitForResponse((r) => r.url().includes('/api/merchant/daily-menu'), { timeout: 5000 })
    await btn.click()
    await response
  })

  await record('merchant /subscriptions 刷新图标可用', async () => {
    await page.goto(`${baseUrl}/merchant/subscriptions`)
    await page.waitForLoadState('networkidle').catch(() => {})
    const btn = page.getByRole('button', { name: '刷新' }).first()
    await btn.waitFor({ timeout: 5000 })
    await btn.click()
    await page.waitForTimeout(700)
  })

  await context.close()
}

// ---------- admin: 隐藏评价 / 洞察页图标刷新 ----------
{
  const context = await browser.newContext({ viewport: { width: 1366, height: 768 } })
  const page = await context.newPage()
  await page.route('**/api/admin/reviews**', (route) =>
    route.fulfill({ json: envelope({ items: [fakeReview], total: 1, page: 1, size: 10 }) }),
  )
  await login(page, 'admin')

  await record('admin /reviews 隐藏评价按钮可用', async () => {
    await page.goto(`${baseUrl}/admin/reviews`)
    await page.waitForLoadState('networkidle').catch(() => {})
    const btn = page.getByRole('button', { name: '隐藏评价' }).first()
    await btn.waitFor({ timeout: 5000 })
    await btn.click()
    await expectDialog(page)
    await closeDialog(page)
  })

  for (const [label, endpoint] of [
    ['刷新趋势', 'trends'],
    ['刷新日志', 'logs'],
    ['刷新登录审计', 'login-audits'],
  ]) {
    await record(`admin /insights ${label}图标可用`, async () => {
      await page.goto(`${baseUrl}/admin/insights`)
      await page.waitForLoadState('networkidle').catch(() => {})
      const btn = page.getByRole('button', { name: label }).first()
      await btn.waitFor({ timeout: 5000 })
      const response = page.waitForResponse((r) => r.url().includes(`/api/admin/${endpoint}`), { timeout: 5000 })
      await btn.click()
      await response
    })
  }

  await context.close()
}

// ---------- consumer: 空菜单占位按钮 + 移动端筛选 ----------
{
  const context = await browser.newContext({ viewport: { width: 1366, height: 768 } })
  const page = await context.newPage()
  await page.route('**/api/daily-menu**', (route) =>
    route.fulfill({
      json: envelope({
        date: '2026-10-31',
        cutoffAt: null,
        pickupNote: null,
        published: true,
        cutoffPassed: false,
        items: [],
      }),
    }),
  )
  await record('consumer /menu 空状态“去商品列表”可用', async () => {
    await page.goto(`${baseUrl}/shop/menu`)
    await page.waitForLoadState('networkidle').catch(() => {})
    const btn = page.getByRole('button', { name: '去商品列表' }).first()
    await btn.waitFor({ timeout: 5000 })
    await btn.click()
    await page.waitForURL('**/shop/products', { timeout: 5000 })
  })
  await context.close()
}

{
  const context = await browser.newContext({ viewport: { width: 375, height: 812 } })
  const page = await context.newPage()
  await record('consumer 移动端筛选抽屉 + 应用筛选可用', async () => {
    await page.goto(`${baseUrl}/shop/products`)
    await page.waitForLoadState('networkidle').catch(() => {})
    await page.getByRole('button', { name: '筛选' }).first().click()
    await page.locator('.mobile-filter-drawer').waitFor({ state: 'visible', timeout: 4000 })
    const priceInputs = page.locator('.mobile-filter-drawer .el-input-number input')
    await priceInputs.nth(0).fill('10')
    await priceInputs.nth(1).fill('1000')
    const response = page.waitForResponse((r) => r.url().includes('/api/products'), { timeout: 5000 })
    await page.getByRole('button', { name: '应用筛选' }).first().click()
    await response
  })
  await context.close()
}

// ---------- consumer: 购物车数量调整 + 删除 ----------
{
  const context = await browser.newContext({ viewport: { width: 1366, height: 768 } })
  const page = await context.newPage()
  await login(page, 'consumer')

  const clearCart = () =>
    page.evaluate(async () => {
      const cart = (await (await fetch('/api/cart')).json()).data
      for (const item of cart) {
        await fetch(`/api/cart/${item.id}`, { method: 'DELETE' })
      }
    })

  await clearCart()
  const added = await page.evaluate(async () => {
    const products = (await (await fetch('/api/products?page=1&size=1')).json()).data
    const detail = (await (await fetch(`/api/products/${products.items[0].id}`)).json()).data
    const sku = detail.skus.find((item) => item.stock > 0)
    const res = await fetch('/api/cart', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ skuId: sku.id, quantity: 1 }),
    })
    return res.ok
  })

  await record('consumer 购物车数量增减与删除可用', async () => {
    if (!added) throw new Error('failed to seed cart')
    await page.goto(`${baseUrl}/shop/cart`)
    await page.locator('.cart-row').first().waitFor({ timeout: 5000 })

    const updated = page.waitForResponse(
      (r) => r.url().includes('/api/cart/') && r.request().method() === 'PUT',
      { timeout: 5000 },
    )
    await page.locator('.el-input-number__increase').first().click()
    await updated
    await page.waitForTimeout(300)
    const quantity = await page.locator('.el-input-number input').first().inputValue()
    if (quantity !== '2') throw new Error(`quantity expected 2, got ${quantity}`)

    await page.locator('.remove-button').first().click()
    const box = page.locator('.el-message-box')
    await box.waitFor({ timeout: 4000 })
    const removed = page.waitForResponse(
      (r) => r.url().includes('/api/cart/') && r.request().method() === 'DELETE',
      { timeout: 5000 },
    )
    await box.getByRole('button', { name: '移除' }).click()
    await removed
    await page.getByText('购物车还是空的').waitFor({ timeout: 5000 })
  })

  await clearCart()
  await context.close()
}

// ---------- 账号下拉菜单：个人中心 / 修改密码 / 退出登录 ----------
for (const [role, command] of [
  ['consumer', '个人中心'],
  ['merchant', '修改密码'],
  ['admin', '修改密码'],
]) {
  const context = await browser.newContext({ viewport: { width: 1366, height: 768 } })
  const page = await context.newPage()
  await login(page, role)

  await record(`${role} 账号菜单“${command}”与“退出登录”可用`, async () => {
    await page.locator('.user-trigger').first().click()
    if (command === '个人中心') {
      await page.getByText('个人中心', { exact: true }).click()
      await page.waitForURL('**/shop/profile', { timeout: 5000 })
    } else {
      await page.getByText('修改密码', { exact: true }).click()
      await expectDialog(page)
      await closeDialog(page)
    }

    await page.locator('.user-trigger').first().click()
    await page.getByText('退出登录', { exact: true }).click()
    await page.waitForURL((url) => url.pathname.startsWith('/login'), { timeout: 5000 })
  })

  await context.close()
}

await browser.close()

const summary = {
  baseUrl,
  channel,
  checks: results.length,
  pass: results.filter((r) => r.status === 'PASS').length,
  fail: results.filter((r) => r.status === 'FAIL').length,
  results,
}
await writeFile(path.join(outDir, 'button-edgecases.json'), JSON.stringify(summary, null, 2))
console.log(`\nTOTAL checks=${summary.checks} pass=${summary.pass} fail=${summary.fail}`)
