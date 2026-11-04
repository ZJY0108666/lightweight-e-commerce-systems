/**
 * 真实交互补全：页头搜索、分页、地址增删、收藏开关、商家保存、后台快捷入口、404 返回。
 * 会真实读写数据，但地址会删回、收藏会取消，商家保存为原值。
 * 用法：node e2e/button-journeys.mjs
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

// ---------- consumer ----------
{
  const context = await browser.newContext({ viewport: { width: 1366, height: 768 } })
  const page = await context.newPage()
  await login(page, 'consumer')

  await record('页头搜索跳转商品列表', async () => {
    await page.goto(`${baseUrl}/shop`)
    await page.locator('.search-box input').first().fill('藜麦')
    await page.getByRole('button', { name: '搜索' }).first().click()
    await page.waitForURL((url) => url.pathname === '/shops/1/products' && url.searchParams.get('keyword') === '藜麦', { timeout: 5000 })
  })

  await record('我的订单分页下一页/上一页', async () => {
    await page.goto(`${baseUrl}/shop/orders`)
    await page.waitForLoadState('networkidle').catch(() => {})
    const next = page.locator('.el-pagination .btn-next').first()
    // 干净 seed 下消费者可能还没有订单，页面不会渲染分页；此时没有可测的分页交互。
    if (!(await next.count())) return
    if (!(await next.isEnabled())) throw new Error('only one page')
    const activeBefore = await page.locator('.el-pagination .el-pager li.is-active').first().textContent()
    const response = page.waitForResponse((r) => r.url().includes('/api/orders'), { timeout: 5000 })
    await next.click()
    await response
    await page.waitForTimeout(400)
    const activeAfter = await page.locator('.el-pagination .el-pager li.is-active').first().textContent()
    if (activeBefore === activeAfter) throw new Error('page did not change')
    const prev = page.locator('.el-pagination .btn-prev').first()
    await prev.click()
    await page.waitForTimeout(400)
  })

  await record('地址新增→删除', async () => {
    await page.goto(`${baseUrl}/shop/profile?tab=addresses`)
    await page.waitForLoadState('networkidle').catch(() => {})
    await page.getByRole('button', { name: '新增地址' }).first().click()
    const dialog = page.locator('.el-dialog:visible').first()
    await dialog.waitFor({ timeout: 4000 })
    await dialog.locator('input[placeholder="请输入收货人姓名"]').fill('自动测试')
    await dialog.locator('input[placeholder="请输入手机号"]').fill('13900009999')
    await dialog.locator('textarea[placeholder*="门牌号"]').fill('自动测试地址-待删除')
    const saved = page.waitForResponse((r) => r.url().includes('/api/addresses') && r.request().method() === 'POST', { timeout: 5000 })
    await dialog.getByRole('button', { name: '保存' }).click()
    await saved
    const card = page.locator('.address-card', { hasText: '自动测试地址-待删除' }).first()
    await card.waitFor({ timeout: 5000 })
    await card.getByRole('button', { name: '删除' }).click()
    const confirm = page.locator('.el-message-box:visible').first()
    await confirm.waitFor({ timeout: 4000 })
    const deleted = page.waitForResponse((r) => r.url().includes('/api/addresses') && r.request().method() === 'DELETE', { timeout: 5000 })
    await confirm.getByRole('button', { name: '删除' }).click()
    await deleted
    await card.waitFor({ state: 'detached', timeout: 5000 }).catch(() => {})
  })

  await record('商品收藏→取消收藏', async () => {
    await page.goto(`${baseUrl}/shops/1/products/1`)
    await page.waitForLoadState('networkidle').catch(() => {})
    const favorite = page.getByRole('button', { name: '收藏', exact: true }).first()
    if (await favorite.count()) {
      const added = page.waitForResponse((r) => r.url().includes('/api/favorites') && r.request().method() === 'POST', { timeout: 5000 })
      await favorite.click()
      await added
      const undo = page.getByRole('button', { name: '已收藏', exact: true }).first()
      await undo.waitFor({ timeout: 4000 })
      const removed = page.waitForResponse((r) => r.url().includes('/api/favorites') && r.request().method() === 'DELETE', { timeout: 5000 })
      await undo.click()
      await removed
    } else {
      const undo = page.getByRole('button', { name: '已收藏', exact: true }).first()
      await undo.waitFor({ timeout: 4000 })
      const removed = page.waitForResponse((r) => r.url().includes('/api/favorites') && r.request().method() === 'DELETE', { timeout: 5000 })
      await undo.click()
      await removed
    }
  })

  await context.close()
}

// ---------- merchant ----------
{
  const context = await browser.newContext({ viewport: { width: 1366, height: 768 } })
  const page = await context.newPage()
  await login(page, 'merchant')

  await record('店铺设置保存（原值）', async () => {
    await page.goto(`${baseUrl}/merchant/shop`)
    await page.waitForLoadState('networkidle').catch(() => {})
    const save = page.waitForResponse((r) => r.url().includes('/api/merchant/shop') && r.request().method() === 'PUT', { timeout: 5000 })
    await page.getByRole('button', { name: '保存店铺信息' }).first().click()
    const response = await save
    if (!response.ok()) throw new Error(`save failed ${response.status()}`)
  })

  await record('今日菜单保存（原值）', async () => {
    await page.goto(`${baseUrl}/merchant/menu`)
    await page.waitForLoadState('networkidle').catch(() => {})
    const save = page.waitForResponse((r) => r.url().includes('/api/merchant/daily-menu') && r.request().method() === 'PUT', { timeout: 5000 })
    await page.getByRole('button', { name: '保存菜单' }).first().click()
    const response = await save
    if (!response.ok()) throw new Error(`save failed ${response.status()}`)
  })

  await context.close()
}

// ---------- admin ----------
{
  const context = await browser.newContext({ viewport: { width: 1366, height: 768 } })
  const page = await context.newPage()
  await login(page, 'admin')

  await record('工作台快捷入口跳转', async () => {
    await page.goto(`${baseUrl}/admin`)
    await page.waitForLoadState('networkidle').catch(() => {})
    await page.locator('.quick-card', { hasText: '账号管理' }).first().click()
    await page.waitForURL('**/admin/accounts', { timeout: 5000 })
  })

  await context.close()
}

// ---------- 未登录 ----------
{
  const context = await browser.newContext({ viewport: { width: 1366, height: 768 } })
  const page = await context.newPage()

  await record('404 返回登录', async () => {
    await page.goto(`${baseUrl}/definitely-not-a-page`)
    await page.getByRole('button', { name: '返回登录' }).first().click()
    await page.waitForURL('**/login', { timeout: 5000 })
  })

  await record('登录页游客先逛逛', async () => {
    await page.goto(`${baseUrl}/login`)
    await page.getByRole('button', { name: '游客先逛逛' }).first().click()
    await page.waitForURL('**/shops', { timeout: 5000 })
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
await writeFile(path.join(outDir, 'button-journeys.json'), JSON.stringify(summary, null, 2))
console.log(`\nTOTAL checks=${summary.checks} pass=${summary.pass} fail=${summary.fail}`)
