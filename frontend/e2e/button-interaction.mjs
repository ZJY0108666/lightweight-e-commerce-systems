/**
 * 按钮交互审计：点击非破坏性按钮，验证是否有可见响应（弹窗/请求/跳转/激活态/下载）。
 * 不点击保存、提交、支付、删除、上下架、审核通过/拒绝等会改数据的按钮。
 * 用法：node e2e/button-interaction.mjs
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

const credentials = {
  consumer: ['consumer', 'Consumer@123'],
  merchant: ['merchant', 'Merchant@123'],
  admin: ['admin', 'Admin@123'],
}

const envelope = (data) => ({ code: 0, message: 'ok', data })

// 支付页不依赖库里恰好有待支付订单：用 mock 覆盖待支付/已支付两种状态。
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

const results = []
const browser = await chromium.launch({ channel, headless: true })

async function login(page, role) {
  const [username, password] = credentials[role]
  await page.goto(`${baseUrl}/login`)
  const inputs = page.locator('input.el-input__inner')
  await inputs.nth(0).fill(username)
  await inputs.nth(1).fill(password)
  await page.locator('button[type="submit"]').click()
  await page.waitForURL((url) => !url.pathname.startsWith('/login'), { timeout: 15000 })
  await page.waitForLoadState('networkidle', { timeout: 15000 }).catch(() => {})
  await page.waitForTimeout(500)
}

const overlayVisible = () =>
  [...document.querySelectorAll('.el-overlay, .el-message-box, .el-dialog, .el-drawer, .el-popper')].some((el) => {
    const rect = el.getBoundingClientRect()
    const style = getComputedStyle(el)
    return rect.width > 0 && rect.height > 0 && style.display !== 'none' && style.visibility !== 'hidden'
  })

async function closeOverlays(page) {
  for (let i = 0; i < 3; i += 1) {
    if (!(await page.evaluate(overlayVisible))) return
    await page.keyboard.press('Escape')
    await page.waitForTimeout(350)
    if (!(await page.evaluate(overlayVisible))) return
    const cancel = page.locator('button:visible', { hasText: /^取消$|^关闭$|^返回$/ }).first()
    if (await cancel.count().catch(() => 0)) {
      await cancel.click({ timeout: 1500 }).catch(() => {})
      await page.waitForTimeout(300)
    }
  }
}

async function action(page, label, expect, options = {}) {
  const scope = options.scope ? page.locator(options.scope) : page
  const locator = (options.locator ?? scope.getByRole('button', { name: label, exact: options.exact ?? false })).first()
  const record = { page: page.url().replace(baseUrl, ''), label, expect, status: 'PASS', detail: '' }
  try {
    if (!(await locator.count())) {
      record.status = 'SKIP'
      record.detail = 'button not present'
      results.push(record)
      return record
    }
    if (!(await locator.isEnabled())) {
      record.status = 'SKIP'
      record.detail = 'button disabled'
      results.push(record)
      return record
    }
    if (options.before) await options.before(page)
    const beforeUrl = page.url()
    const beforeClass = (await locator.getAttribute('class')) ?? ''
    const beforeCount = options.selector ? await page.locator(options.selector).count() : 0
    let apiRequests = 0
    const onRequest = (request) => {
      if (request.url().includes('/api/')) apiRequests += 1
    }
    page.on('request', onRequest)
    const downloadPromise = expect === 'download' ? page.waitForEvent('download', { timeout: 4000 }).catch(() => null) : null

    await locator.click({ timeout: 4000 })
    await page.waitForTimeout(expect === 'url' ? 900 : 700)

    let ok = false
    if (expect === 'dialog') {
      await page
        .waitForFunction(overlayVisible, { timeout: 2500 })
        .catch(() => {})
      ok = await page.evaluate(overlayVisible)
    } else if (expect === 'network') {
      for (let i = 0; i < 10 && apiRequests === 0; i += 1) await page.waitForTimeout(200)
      ok = apiRequests > 0
    } else if (expect === 'url') {
      await page
        .waitForFunction((u) => window.location.href !== u, beforeUrl, { timeout: 4000 })
        .catch(() => {})
      ok = page.url() !== beforeUrl
    } else if (expect === 'download') {
      ok = Boolean(await downloadPromise)
    } else if (expect === 'active') {
      await page.waitForTimeout(300)
      const afterClass = (await locator.getAttribute('class').catch(() => '')) ?? ''
      ok = afterClass !== beforeClass || apiRequests > 0
    } else if (expect === 'closed') {
      await page.waitForTimeout(600)
      ok = !(await page.evaluate(overlayVisible))
    } else if (expect === 'count') {
      await page.waitForTimeout(300)
      const afterCount = await page.locator(options.selector).count()
      ok = afterCount > beforeCount
      record.detail = `${beforeCount} -> ${afterCount}`
    } else {
      const urlChanged = page.url() !== beforeUrl
      const hasOverlay = await page.evaluate(overlayVisible)
      ok = urlChanged || hasOverlay || apiRequests > 0
    }

    page.off('request', onRequest)
    await downloadPromise
    record.status = ok ? 'PASS' : 'FAIL'
    if (!ok) record.detail = `no response (api=${apiRequests})`
    if (expect === 'network') record.detail = `api requests=${apiRequests}`
    results.push(record)
    if (!options.keepOpen) await closeOverlays(page)
  } catch (error) {
    record.status = 'FAIL'
    record.detail = String(error?.message ?? error).split('\n')[0].slice(0, 160)
    results.push(record)
    await closeOverlays(page).catch(() => {})
  }
  return record
}

async function gotoRoute(page, route) {
  await page.goto(`${baseUrl}${route}`, { waitUntil: 'domcontentloaded', timeout: 20000 })
  await page.waitForLoadState('networkidle', { timeout: 15000 }).catch(() => {})
  await page.waitForTimeout(800)
}

async function runPage(page, role, route, actions) {
  await gotoRoute(page, route)
  const failed = []
  for (const [label, expect, options] of actions) {
    // 上一个动作可能已经跳离本页，先回到被测页面
    if (new URL(page.url()).pathname !== route.split('?')[0]) {
      await gotoRoute(page, route)
    }
    const r = await action(page, label, expect, options)
    const icon = r.status === 'PASS' ? 'OK ' : r.status === 'SKIP' ? '-- ' : 'XX '
    console.log(`${icon}${role} ${route} :: ${label} [${expect}] ${r.detail}`)
    if (r.status === 'FAIL') failed.push(r)
  }
  return failed
}

// ---------------- guest ----------------
const guest = await (async () => {
  const context = await browser.newContext({ viewport: { width: 1366, height: 768 }, acceptDownloads: true })
  const page = await context.newPage()
  const failures = []

  failures.push(
    ...(await runPage(page, 'guest', '/login', [
      ['注册消费者账号', 'dialog', { keepOpen: true }],
      ['取消', 'closed'],
      ['游客先逛逛', 'url'],
    ])),
  )
  failures.push(...(await runPage(page, 'guest', '/__audit_not_found__', [['返回登录', 'url']])))

  await context.close()
  return failures
})()

// ---------------- consumer ----------------
const consumer = await (async () => {
  const context = await browser.newContext({ viewport: { width: 1366, height: 768 }, acceptDownloads: true })
  const page = await context.newPage()
  await login(page, 'consumer')
  await page.route('**/api/orders/EC-AUDIT-*', async (route) => {
    const orderNo = new URL(route.request().url()).pathname.split('/').pop()
    const order = mockOrders[orderNo]
    if (!order) return route.fallback()
    await route.fulfill({ json: envelope(order) })
  })
  const failures = []
  const ids = await page.evaluate(async () => {
    const j = async (u) => (await (await fetch(u)).json()).data
    const products = await j('/api/products?page=1&size=3')
    const orders = await j('/api/orders?page=1&size=5')
    const sales = await j('/api/after-sales?page=1&size=5')
    return {
      productId: products?.items?.[0]?.id,
      orderNo: orders?.items?.[0]?.orderNo,
      saleNo: sales?.items?.[0]?.afterSaleNo,
    }
  })

  failures.push(
    ...(await runPage(page, 'consumer', '/shop', [
      ['开始选购', 'url'],
      ['我的订单', 'url'],
      [
        '搜索',
        'url',
        {
          before: async (p) => {
            await p.locator('.search-box input').first().fill('沙拉')
          },
        },
      ],
    ])),
  )
  failures.push(
    ...(await runPage(page, 'consumer', '/shop/menu', [
      ['订阅午餐', 'dialog'],
      ['刷新菜单', 'network'],
      ['去商品列表', 'url'],
    ])),
  )
  failures.push(
    ...(await runPage(page, 'consumer', '/shop/products', [
      [
        '应用',
        'network',
        {
          before: async (p) => {
            const priceInputs = p.locator('.filter-row .el-input-number input')
            await priceInputs.nth(0).fill('10')
            await priceInputs.nth(1).fill('1000')
          },
        },
      ],
    ])),
  )
  if (ids.productId) {
    failures.push(
      ...(await runPage(page, 'consumer', `/shop/products/${ids.productId}`, [
        ['返回', 'any'],
      ])),
    )
  }
  failures.push(
    ...(await runPage(page, 'consumer', '/shop/orders', [
      ['查询', 'network'],
      ['重置', 'any'],
      ['查看详情', 'url'],
    ])),
  )
  failures.push(
    ...(await runPage(page, 'consumer', '/shop/profile', [
      ['修改密码', 'dialog'],
      ['收货地址', 'active'],
      ['新增地址', 'dialog'],
      ['我的收藏', 'active'],
      ['我的评价', 'active'],
      ['我的订阅', 'active'],
      ['站内消息', 'active'],
      ['个人资料', 'active'],
    ])),
  )
  failures.push(
    ...(await runPage(page, 'consumer', '/shop/pay/EC-AUDIT-PENDING', [['稍后再付', 'url']])),
  )
  failures.push(
    ...(await runPage(page, 'consumer', '/shop/pay/EC-AUDIT-PAID', [
      ['查看订单详情', 'url'],
      ['继续逛逛', 'url'],
    ])),
  )
  failures.push(
    ...(await runPage(page, 'consumer', '/shop/after-sales', [
      ['刷新', 'network'],
      ['查看进度', 'url'],
    ])),
  )
  if (ids.saleNo) {
    failures.push(
      ...(await runPage(page, 'consumer', `/shop/after-sales/${ids.saleNo}`, [['查看订单', 'url']])),
    )
  }
  await context.close()
  return failures
})()

// ---------------- merchant ----------------
const merchant = await (async () => {
  const context = await browser.newContext({ viewport: { width: 1366, height: 768 }, acceptDownloads: true })
  const page = await context.newPage()
  await login(page, 'merchant')
  const failures = []
  const productId = await page.evaluate(async () => {
    const res = await (await fetch('/api/merchant/products?page=1&size=3')).json()
    return res.data?.items?.[0]?.id
  })

  failures.push(
    ...(await runPage(page, 'merchant', '/merchant/overview', [['刷新数据', 'network']])),
  )
  failures.push(
    ...(await runPage(page, 'merchant', '/merchant/menu', [['刷新', 'network']])),
  )
  failures.push(
    ...(await runPage(page, 'merchant', '/merchant/ai', [['AI 写回复', 'dialog']])),
  )
  failures.push(
    ...(await runPage(page, 'merchant', '/merchant/customers', [['新客', 'active'], ['全部顾客', 'active']])),
  )
  failures.push(
    ...(await runPage(page, 'merchant', '/merchant/orders', [
      ['查询', 'network'],
      ['重置', 'any'],
    ])),
  )
  failures.push(
    ...(await runPage(page, 'merchant', '/merchant/after-sales', [
      ['查询', 'network'],
      ['重置', 'any'],
    ])),
  )
  failures.push(
    ...(await runPage(page, 'merchant', '/merchant/products', [
      ['新增商品', 'url'],
      ['编辑', 'url'],
    ])),
  )
  failures.push(
    ...(await runPage(page, 'merchant', '/merchant/products/new', [
      ['新增 SKU', 'count', { selector: '.sku-row' }],
      ['返回商品管理', 'url'],
    ])),
  )
  failures.push(
    ...(await runPage(page, 'merchant', '/merchant/inventory', [
      ['搜索', 'network'],
      ['调整库存', 'dialog'],
    ])),
  )
  failures.push(
    ...(await runPage(page, 'merchant', '/merchant/reviews', [['回复评价', 'dialog']])),
  )
  failures.push(
    ...(await runPage(page, 'merchant', '/merchant/shop', [['重新读取', 'network']])),
  )
  if (productId) {
    failures.push(
      ...(await runPage(page, 'merchant', `/merchant/products/${productId}/edit`, [['返回商品管理', 'url']])),
    )
  }
  await context.close()
  return failures
})()

// ---------------- admin ----------------
const admin = await (async () => {
  const context = await browser.newContext({ viewport: { width: 1366, height: 768 }, acceptDownloads: true })
  const page = await context.newPage()
  await login(page, 'admin')
  const failures = []

  failures.push(
    ...(await runPage(page, 'admin', '/admin/accounts', [
      ['商家账号', 'active'],
      ['查询', 'network'],
      ['刷新', 'network'],
      ['新增商家', 'dialog'],
      ['重置密码', 'dialog'],
      ['禁用账号', 'dialog'],
      ['消费者账号', 'active'],
    ])),
  )
  failures.push(
    ...(await runPage(page, 'admin', '/admin/catalog', [
      ['新增分类', 'dialog'],
      ['编辑', 'dialog'],
      ['商品监管', 'active'],
      ['查询', 'network'],
      ['强制下架', 'dialog'],
      ['一级分类', 'active'],
    ])),
  )
  failures.push(
    ...(await runPage(page, 'admin', '/admin/orders', [
      ['全量售后', 'active'],
      ['查询', 'network'],
      ['刷新', 'network'],
      ['查看', 'dialog'],
      ['全量订单', 'active'],
    ])),
  )
  failures.push(
    ...(await runPage(page, 'admin', '/admin/reviews', [
      ['查询', 'network'],
      ['刷新', 'network'],
      ['隐藏评价', 'dialog'],
      ['举报处理', 'active'],
      ['刷新', 'network'],
      ['全量评价', 'active'],
    ])),
  )
  failures.push(
    ...(await runPage(page, 'admin', '/admin/insights', [
      ['刷新数据', 'network'],
      ['查询', 'network'],
      ['导出 CSV', 'download'],
    ])),
  )
  await context.close()
  return failures
})()

await browser.close()

const all = [...guest, ...consumer, ...merchant, ...admin]
const summary = {
  baseUrl,
  channel,
  checks: results.length,
  pass: results.filter((r) => r.status === 'PASS').length,
  skip: results.filter((r) => r.status === 'SKIP').length,
  fail: results.filter((r) => r.status === 'FAIL').length,
  failures: all,
  results,
}
await writeFile(path.join(outDir, 'button-interaction.json'), JSON.stringify(summary, null, 2))
console.log(`\nTOTAL checks=${summary.checks} pass=${summary.pass} skip=${summary.skip} fail=${summary.fail}`)
if (summary.fail) {
  console.log('FAILURES:')
  for (const f of all) console.log(` - ${f.page} "${f.label}" ${f.detail}`)
}
