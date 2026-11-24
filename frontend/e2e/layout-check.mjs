import { chromium } from 'playwright-core'
import { mkdir, writeFile } from 'node:fs/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const here = path.dirname(fileURLToPath(import.meta.url))
const projectRoot = path.resolve(here, '..', '..')
const outDir = path.join(projectRoot, 'docs', 'm4')
const baseUrl = process.env.EC_BASE_URL ?? 'http://127.0.0.1:5173'
const channel = process.env.EC_CHANNEL ?? 'msedge'
await mkdir(outDir, { recursive: true })

const viewports = [
  { key: '1366x768', width: 1366, height: 768 },
  { key: '1920x1080', width: 1920, height: 1080 },
  { key: '375x812', width: 375, height: 812 },
]

const pages = [
  { role: 'consumer', path: '/shops', name: 'consumer-shops', allWidths: true },
  { role: 'consumer', path: '/shops/1', name: 'consumer-home', allWidths: true },
  { role: 'consumer', path: '/shops/1/menu', name: 'consumer-menu', allWidths: true },
  { role: 'consumer', path: '/shops/1/plan', name: 'consumer-plan', allWidths: true },
  { role: 'consumer', path: '/shops/1/products/1', name: 'consumer-product', allWidths: true },
  { role: 'consumer', path: '/shop/orders', name: 'consumer-orders', allWidths: true },
  { role: 'consumer', path: '/shop/profile?tab=messages', name: 'consumer-messages', allWidths: true },
  { role: 'consumer', path: '/shop/profile?tab=subscriptions', name: 'consumer-subscriptions', allWidths: true },
  { role: 'merchant', path: '/merchant/prep', name: 'merchant-prep', allWidths: true },
  { role: 'merchant', path: '/merchant/pickups', name: 'merchant-pickups', allWidths: true },
  { role: 'merchant', path: '/merchant/orders', name: 'merchant-orders', allWidths: true },
  { role: 'merchant', path: '/merchant/products', name: 'merchant-products', allWidths: false },
  { role: 'merchant', path: '/merchant/reviews', name: 'merchant-reviews', allWidths: false },
  { role: 'merchant', path: '/merchant/inventory', name: 'merchant-inventory', allWidths: false },
  { role: 'admin', path: '/admin', name: 'admin-dashboard', allWidths: false },
  { role: 'admin', path: '/admin/accounts', name: 'admin-accounts', allWidths: false },
  { role: 'admin', path: '/admin/shops', name: 'admin-shops', allWidths: false },
  { role: 'admin', path: '/admin/orders', name: 'admin-orders', allWidths: false },
  { role: 'admin', path: '/admin/reviews', name: 'admin-reviews', allWidths: false },
  { role: 'admin', path: '/admin/insights', name: 'admin-insights', allWidths: false },
]

const credentials = {
  consumer: ['consumer', 'Consumer@123'],
  merchant: ['merchant', 'Merchant@123'],
  admin: ['admin', 'Admin@123'],
}

const browser = await chromium.launch({ channel, headless: true })
const results = []

async function login(page, role) {
  const [username, password] = credentials[role]
  await page.goto(`${baseUrl}/login`)
  const inputs = page.locator('input.el-input__inner')
  await inputs.nth(0).fill(username)
  await inputs.nth(1).fill(password)
  await page.locator('button[type="submit"]').click()
  await page.waitForURL((url) => !url.pathname.startsWith('/login'), { timeout: 10000 })
}

for (const viewport of viewports) {
  const contexts = {}
  for (const role of ['consumer', 'merchant', 'admin']) {
    const context = await browser.newContext({ viewport: { width: viewport.width, height: viewport.height } })
    const page = await context.newPage()
    await login(page, role)
    contexts[role] = { context, page }
  }

  for (const item of pages) {
    if (!item.allWidths && viewport.width < 1000) continue
    const { page } = contexts[item.role]
    const consoleErrors = []
    const listener = (message) => {
      if (message.type() === 'error') consoleErrors.push(message.text())
    }
    page.on('console', listener)
    const started = Date.now()
    await page.goto(`${baseUrl}${item.path}`, { waitUntil: 'domcontentloaded', timeout: 15000 })
    await page.locator('h1').first().waitFor({ timeout: 10000 })
    const loadMs = Date.now() - started
    await page.waitForTimeout(400)
    const metrics = await page.evaluate(() => {
      const doc = document.documentElement
      const body = document.body
      return {
        innerWidth: window.innerWidth,
        docScrollWidth: doc.scrollWidth,
        bodyScrollWidth: body.scrollWidth,
        overflowX: Math.max(doc.scrollWidth, body.scrollWidth) - window.innerWidth,
        heading: document.querySelector('h1')?.textContent?.trim() ?? '',
      }
    })
    page.off('console', listener)
    const screenshot = path.join(outDir, `${channel}-${viewport.key}-${item.name}.png`)
    await page.screenshot({ path: screenshot, fullPage: true })
    results.push({
      channel,
      viewport: viewport.key,
      role: item.role,
      path: item.path,
      name: item.name,
      loadMs,
      ...metrics,
      consoleErrors,
      screenshot: path.relative(projectRoot, screenshot).replaceAll('\\', '/'),
    })
    console.log(`${viewport.key} ${item.name}: load=${loadMs}ms overflow=${metrics.overflowX}px errors=${consoleErrors.length}`)
  }

  for (const role of Object.keys(contexts)) {
    await contexts[role].context.close()
  }
}

await browser.close()
const summary = {
  channel,
  baseUrl,
  viewports: viewports.map((v) => v.key),
  pages: results.length,
  maxOverflowX: Math.max(...results.map((item) => item.overflowX)),
  maxLoadMs: Math.max(...results.map((item) => item.loadMs)),
  p95LoadMs: (() => {
    const sorted = results.map((item) => item.loadMs).sort((a, b) => a - b)
    return sorted[Math.min(sorted.length - 1, Math.ceil(sorted.length * 0.95) - 1)]
  })(),
  consoleErrors: results.reduce((sum, item) => sum + item.consoleErrors.length, 0),
  overflowPages: results.filter((item) => item.overflowX > 2).map((item) => `${item.viewport} ${item.name} +${item.overflowX}px`),
  createdAt: new Date().toISOString(),
  results,
}
await writeFile(path.join(outDir, `layout-results-${channel}.json`), JSON.stringify(summary, null, 2))
console.log(JSON.stringify({ ...summary, results: undefined }, null, 2))
