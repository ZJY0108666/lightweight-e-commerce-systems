/**
 * 按钮可点击性审计：登录三种角色，遍历页面，检查每个可见按钮是否被禁用/被遮挡。
 * 用法：npm run audit:buttons   可选 EC_BASE_URL / EC_CHANNEL / EC_VIEWPORT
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
const [width, height] = (process.env.EC_VIEWPORT ?? '1366x768').split('x').map(Number)
await mkdir(outDir, { recursive: true })

const credentials = {
  consumer: ['consumer', 'Consumer@123'],
  merchant: ['merchant', 'Merchant@123'],
  admin: ['admin', 'Admin@123'],
}

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

const api = async (page, url) => {
  for (let attempt = 0; attempt < 4; attempt += 1) {
    try {
      return await page.evaluate(async (u) => {
        const res = await fetch(u)
        return res.ok ? await res.json() : null
      }, url)
    } catch (error) {
      if (attempt === 3) throw error
      await sleep(800)
    }
  }
  return null
}

async function settle(page) {
  await page.waitForLoadState('networkidle', { timeout: 15000 }).catch(() => {})
  await page.waitForTimeout(600)
}

async function consumerRoutes(page) {
  const [products, orders, afterSales] = await Promise.all([
    api(page, '/api/shops/1/products?page=1&size=3'),
    api(page, '/api/orders?page=1&size=5'),
    api(page, '/api/after-sales?page=1&size=5'),
  ])
  const productId = products?.data?.items?.[0]?.id
  const orderNo = orders?.data?.items?.[0]?.orderNo
  const afterSaleNo = afterSales?.data?.items?.[0]?.afterSaleNo
  const routes = [
    '/shops',
    '/shops/1',
    '/shops/1/menu',
    '/shops/1/products',
    productId && `/shops/1/products/${productId}`,
    '/shop/cart',
    '/shop/checkout',
    '/shop/orders',
    orderNo && `/shop/orders/${orderNo}`,
    '/shop/profile',
    '/shop/profile?tab=favorites',
    '/shop/profile?tab=messages',
    '/shop/profile?tab=addresses',
    '/shop/after-sales',
    afterSaleNo && `/shop/after-sales/${afterSaleNo}`,
  ]
  return routes.filter(Boolean)
}

async function merchantRoutes(page) {
  const products = await api(page, '/api/merchant/products?page=1&size=3')
  const productId = products?.data?.items?.[0]?.id
  return [
    '/merchant/overview',
    '/merchant/menu',
    '/merchant/subscriptions',
    '/merchant/ai',
    '/merchant/customers',
    '/merchant/orders',
    '/merchant/after-sales',
    '/merchant/products',
    '/merchant/products/new',
    productId && `/merchant/products/${productId}/edit`,
    '/merchant/inventory',
    '/merchant/reviews',
    '/merchant/shop',
    '/merchant/messages',
  ].filter(Boolean)
}

async function adminRoutes() {
  return ['/admin', '/admin/accounts', '/admin/shops', '/admin/catalog', '/admin/orders', '/admin/reviews', '/admin/insights']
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
  await page.waitForURL((url) => !url.pathname.startsWith('/login'), { timeout: 15000 })
  await settle(page)
}

// 在浏览器里检查单个按钮：禁用状态、可见性、中心点命中的元素
const inspectButtons = () => {
  const describe = (el) => {
    if (!el) return 'null'
    const cls = typeof el.className === 'string' ? el.className.split(/\s+/).filter(Boolean).slice(0, 4).join('.') : ''
    return `${el.tagName.toLowerCase()}${cls ? '.' + cls : ''}`
  }
  const buttons = [...document.querySelectorAll('button')]
  return buttons.map((el) => {
    const rect = el.getBoundingClientRect()
    const style = getComputedStyle(el)
    const visible =
      rect.width > 0 &&
      rect.height > 0 &&
      style.visibility !== 'hidden' &&
      style.display !== 'none' &&
      Number(style.opacity) > 0.01
    if (!visible) return null
    let pointerBlocked = null
    for (let node = el; node; node = node.parentElement) {
      if (getComputedStyle(node).pointerEvents === 'none') {
        pointerBlocked = describe(node)
        break
      }
    }
    el.scrollIntoView({ block: 'center', inline: 'center' })
    const r = el.getBoundingClientRect()
    const cx = Math.min(Math.max(r.left + r.width / 2, 0), window.innerWidth - 1)
    const cy = Math.min(Math.max(r.top + r.height / 2, 0), window.innerHeight - 1)
    const hit = document.elementFromPoint(cx, cy)
    const selfHit = hit === el || el.contains(hit)
    return {
      text: (el.innerText || el.getAttribute('aria-label') || el.getAttribute('title') || el.textContent || '')
        .replace(/\s+/g, ' ')
        .trim()
        .slice(0, 40),
      disabled: el.disabled === true,
      ariaDisabled: el.getAttribute('aria-disabled') === 'true',
      classDisabled: el.classList.contains('is-disabled'),
      pointerBlocked,
      covered: !selfHit,
      coveredBy: selfHit ? null : describe(hit),
      hitTag: hit ? hit.tagName.toLowerCase() : null,
      rect: { top: Math.round(r.top), left: Math.round(r.left), width: Math.round(r.width), height: Math.round(r.height) },
    }
  }).filter(Boolean)
}

for (const role of ['consumer', 'merchant', 'admin']) {
  const context = await browser.newContext({ viewport: { width, height } })
  const page = await context.newPage()
  await login(page, role)
  const routes =
    role === 'consumer' ? await consumerRoutes(page) : role === 'merchant' ? await merchantRoutes(page) : await adminRoutes()

  for (const route of routes) {
    const consoleErrors = []
    const failedRequests = []
    const pageErrors = []
    const onConsole = (message) => {
      if (message.type() === 'error') consoleErrors.push(message.text())
    }
    const onResponse = (response) => {
      if (response.status() >= 400 && response.url().includes('/api/')) {
        failedRequests.push(`${response.status()} ${new URL(response.url()).pathname}`)
      }
    }
    const onPageError = (error) => pageErrors.push(error.message)
    page.on('console', onConsole)
    page.on('response', onResponse)
    page.on('pageerror', onPageError)
    await page.goto(`${baseUrl}${route}`, { waitUntil: 'domcontentloaded', timeout: 20000 })
    await settle(page)
    const buttons = await page.evaluate(inspectButtons)
    await page.waitForTimeout(100)
    page.off('console', onConsole)
    page.off('response', onResponse)
    page.off('pageerror', onPageError)

    const heading = (await page.locator('h1').first().textContent().catch(() => ''))?.trim() ?? ''
    const fatalConsole = consoleErrors.filter((text) =>
      /Failed to fetch dynamically imported module|504 \(Outdated Optimize Dep\)/.test(text),
    )
    // 无售后时按订单查售后返回 404 属于正常业务语义，前端已兜底
    const fatalRequests = failedRequests.filter(
      (item) => !/^404 \/api\/after-sales\/by-order\//.test(item),
    )
    const healthy = Boolean(heading) && fatalConsole.length === 0 && fatalRequests.length === 0 && pageErrors.length === 0

    const problems = buttons.filter((b) => b.disabled || b.ariaDisabled || b.classDisabled || b.covered || b.pointerBlocked)
    const name = route.replace(/[/?=&]+/g, '_').replace(/^_+|_+$/g, '') || 'root'
    let screenshot = ''
    if (!healthy || problems.length > 0) {
      const screenshotPath = path.join(outDir, `${width}x${height}-${role}-${name}.png`)
      await page.screenshot({ path: screenshotPath, fullPage: true })
      screenshot = path.relative(projectRoot, screenshotPath).replaceAll('\\', '/')
    }
    results.push({
      role,
      route,
      heading,
      healthy,
      pageErrors,
      fatalConsole,
      fatalRequests,
      buttons: buttons.length,
      problems,
      consoleErrors,
      failedRequests,
      screenshot,
    })
    console.log(
      `${healthy ? 'OK ' : 'XX '}${role.padEnd(9)} ${route.padEnd(40)} h1=${heading.slice(0, 16).padEnd(16)} buttons=${String(buttons.length).padStart(2)} problems=${problems.length} apiErrors=${failedRequests.length}`,
    )
    for (const p of problems) {
      console.log(`   ↳ "${p.text}" ${p.disabled || p.classDisabled || p.ariaDisabled ? '[DISABLED]' : ''}${p.covered ? ` [COVERED by ${p.coveredBy}]` : ''}${p.pointerBlocked ? ` [POINTER-EVENTS none on ${p.pointerBlocked}]` : ''}`)
    }
    if (failedRequests.length) console.log(`   ↳ API: ${failedRequests.join(', ')}`)
    if (consoleErrors.length) console.log(`   ↳ console: ${consoleErrors.slice(0, 3).join(' | ')}`)
  }
  await context.close()
}

await browser.close()

const totalButtons = results.reduce((sum, r) => sum + r.buttons, 0)
const totalProblems = results.reduce((sum, r) => sum + r.problems.length, 0)
const unhealthy = results.filter((r) => !r.healthy)
const summary = { baseUrl, channel, viewport: `${width}x${height}`, pages: results.length, healthyPages: results.length - unhealthy.length, unhealthy, totalButtons, totalProblems, results }
await writeFile(path.join(outDir, `button-audit-${width}x${height}.json`), JSON.stringify(summary, null, 2))
console.log(`\nTOTAL pages=${results.length} healthy=${results.length - unhealthy.length} buttons=${totalButtons} problems=${totalProblems}`)
const reportPath = path.join(outDir, `button-audit-${width}x${height}.json`)
if (unhealthy.length) {
  console.log('UNHEALTHY:')
  for (const r of unhealthy) console.log(` - ${r.role} ${r.route} h1="${r.heading}" pageErrors=${r.pageErrors.length} fatalApi=${r.fatalRequests.join(',')} fatalConsole=${r.fatalConsole.length}`)
}
console.log(`report: ${reportPath}`)
