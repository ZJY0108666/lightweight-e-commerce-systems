/**
 * 按钮可点击性审计：登录三种角色，遍历页面，检查每个可见按钮是否被禁用/被遮挡。
 * 用法：
 *   npm run audit:buttons                 # 桌面 1366x768
 *   npm run audit:buttons:mobile          # 移动 375x812
 *   EC_BASE_URL / EC_CHANNEL / EC_VIEWPORT 可覆盖默认值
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
const argViewport = process.argv.find((arg) => arg.startsWith('--viewport='))?.split('=')[1]
const [width, height] = (argViewport ?? process.env.EC_VIEWPORT ?? '1366x768').split('x').map(Number)
const viewportTag = `${width}x${height}`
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

// 支付页的两个关键状态用 mock 覆盖，避免依赖库里恰好存在待支付订单（待支付订单只有 2 分钟寿命）。
const fakeOrder = (status, statusLabel, extra = {}) => ({
  orderNo: `EC-AUDIT-${status}`,
  status,
  statusLabel,
  totalCents: 2500,
  receiver: '审计顾客',
  phone: '13800000000',
  addressLine: '上海市徐汇区审计路 1 号',
  logisticsCompany: null,
  logisticsNo: null,
  createdAt: '2026-10-31T12:00:00',
  paidAt: null,
  shippedAt: null,
  completedAt: null,
  cancelDeadline: new Date(Date.now() + 30 * 60 * 1000).toISOString(),
  autoConfirmDeadline: null,
  items: [
    {
      id: 1,
      spuId: 9,
      skuId: 13,
      spuTitle: '审计轻食盒',
      skuName: '标准份',
      mainImage: '/products/quinoa-bowl.svg',
      priceCents: 2500,
      quantity: 1,
      subtotalCents: 2500,
      reviewed: false,
    },
  ],
  reviewDeadline: null,
  userId: 1,
  shopId: 1,
  ...extra,
})

const mockOrders = {
  'EC-AUDIT-PENDING': fakeOrder('PENDING_PAYMENT', '待支付'),
  'EC-AUDIT-PAID': fakeOrder('PENDING_SHIPMENT', '待发货', {
    paidAt: '2026-10-31T12:01:00',
    cancelDeadline: null,
  }),
}

async function guestRoutes(page) {
  const products = await api(page, '/api/products?page=1&size=1')
  const productId = products?.data?.items?.[0]?.id
  return [
    '/login',
    '/shop',
    '/shop/menu',
    '/shop/products',
    productId && `/shop/products/${productId}`,
    '/__audit_not_found__',
  ].filter(Boolean)
}

async function consumerRoutes(page) {
  const [products, orders, afterSales] = await Promise.all([
    api(page, '/api/products?page=1&size=3'),
    api(page, '/api/orders?page=1&size=5'),
    api(page, '/api/after-sales?page=1&size=5'),
  ])
  const productId = products?.data?.items?.[0]?.id
  const orderNo = orders?.data?.items?.[0]?.orderNo
  const afterSaleNo = afterSales?.data?.items?.[0]?.afterSaleNo
  const routes = [
    '/shop',
    '/shop/menu',
    '/shop/products',
    productId && `/shop/products/${productId}`,
    '/shop/cart',
    '/shop/checkout',
    '/shop/orders',
    orderNo && `/shop/orders/${orderNo}`,
    '/shop/pay/EC-AUDIT-PENDING',
    '/shop/pay/EC-AUDIT-PAID',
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
  return ['/admin', '/admin/accounts', '/admin/catalog', '/admin/orders', '/admin/reviews', '/admin/insights']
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

for (const role of ['guest', 'consumer', 'merchant', 'admin']) {
  const context = await browser.newContext({ viewport: { width, height } })
  const page = await context.newPage()

  if (role === 'guest') {
    await page.goto(`${baseUrl}/shop`, { waitUntil: 'domcontentloaded', timeout: 20000 })
    await settle(page)
  } else {
    await login(page, role)
  }

  if (role === 'consumer') {
    await page.route('**/api/orders/EC-AUDIT-*', async (route) => {
      const orderNo = new URL(route.request().url()).pathname.split('/').pop()
      const order = mockOrders[orderNo]
      if (!order) return route.fallback()
      await route.fulfill({ json: { code: 0, message: 'ok', data: order } })
    })
  }

  const routes =
    role === 'guest'
      ? await guestRoutes(page)
      : role === 'consumer'
        ? await consumerRoutes(page)
        : role === 'merchant'
          ? await merchantRoutes(page)
          : await adminRoutes()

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

    const heading =
      (await page.locator('.login-card h2, .el-result__title, h1, h2').first().textContent().catch(() => ''))?.trim() ??
      ''
    const fatalConsole = consoleErrors.filter((text) =>
      /Failed to fetch dynamically imported module|504 \(Outdated Optimize Dep\)/.test(text),
    )
    // 以下响应属于正常业务语义：
    // - 无售后时按订单查售后返回 404，前端已兜底；
    // - 未登录时恢复会话探测返回 401。
    const fatalRequests = failedRequests.filter(
      (item) => !/^404 \/api\/after-sales\/by-order\//.test(item) && !/^401 \/api\/auth\/me$/.test(item),
    )
    const healthy = Boolean(heading) && fatalConsole.length === 0 && fatalRequests.length === 0 && pageErrors.length === 0

    const name = route.replace(/[/?=&]+/g, '_').replace(/^_+|_+$/g, '') || 'root'
    const screenshot = path.join(outDir, `${role}-${name}-${viewportTag}.png`)
    await page.screenshot({ path: screenshot, fullPage: true })

    // 被禁用通常是业务预期（首页的“上一页”、未选中时的批量操作等），单独记录，不当作故障。
    const disabledButtons = buttons.filter((b) => b.disabled || b.ariaDisabled || b.classDisabled)
    const problems = buttons.filter((b) => b.covered || b.pointerBlocked)
    results.push({
      role,
      route,
      heading,
      healthy,
      pageErrors,
      fatalConsole,
      fatalRequests,
      buttons: buttons.length,
      disabledButtons,
      problems,
      consoleErrors,
      failedRequests,
      screenshot: path.relative(projectRoot, screenshot).replaceAll('\\', '/'),
    })
    console.log(
      `${healthy ? 'OK ' : 'XX '}${role.padEnd(9)} ${route.padEnd(44)} h1=${heading.slice(0, 16).padEnd(16)} buttons=${String(buttons.length).padStart(2)} disabled=${disabledButtons.length} problems=${problems.length} apiErrors=${failedRequests.length}`,
    )
    for (const p of problems) {
      console.log(`   ↳ "${p.text}"${p.covered ? ` [COVERED by ${p.coveredBy}]` : ''}${p.pointerBlocked ? ` [POINTER-EVENTS none on ${p.pointerBlocked}]` : ''}`)
    }
    if (failedRequests.length) console.log(`   ↳ API: ${failedRequests.join(', ')}`)
    if (consoleErrors.length) console.log(`   ↳ console: ${consoleErrors.slice(0, 3).join(' | ')}`)
  }
  await context.close()
}

await browser.close()

const totalButtons = results.reduce((sum, r) => sum + r.buttons, 0)
const totalDisabled = results.reduce((sum, r) => sum + r.disabledButtons.length, 0)
const totalProblems = results.reduce((sum, r) => sum + r.problems.length, 0)
const unhealthy = results.filter((r) => !r.healthy)
const summary = {
  baseUrl,
  channel,
  viewport: viewportTag,
  pages: results.length,
  healthyPages: results.length - unhealthy.length,
  unhealthy,
  totalButtons,
  totalDisabled,
  totalProblems,
  results,
}
await writeFile(path.join(outDir, `button-audit-${viewportTag}.json`), JSON.stringify(summary, null, 2))
console.log(`\nTOTAL viewport=${viewportTag} pages=${results.length} healthy=${results.length - unhealthy.length} buttons=${totalButtons} disabled=${totalDisabled} problems=${totalProblems}`)
if (unhealthy.length) {
  console.log('UNHEALTHY:')
  for (const r of unhealthy) console.log(` - ${r.role} ${r.route} h1="${r.heading}" pageErrors=${r.pageErrors.length} fatalApi=${r.fatalRequests.join(',')} fatalConsole=${r.fatalConsole.length}`)
}
console.log(`report: ${path.join(outDir, `button-audit-${viewportTag}.json`)}`)
