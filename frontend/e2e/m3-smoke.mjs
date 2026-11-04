import { chromium } from 'playwright-core'
import { mkdir } from 'node:fs/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const here = path.dirname(fileURLToPath(import.meta.url))
const projectRoot = path.resolve(here, '..', '..')
const outDir = path.join(projectRoot, 'docs', 'm3')
const baseUrl = process.env.EC_BASE_URL ?? 'http://127.0.0.1:5173'

await mkdir(outDir, { recursive: true })

const browser = await chromium.launch({ channel: 'msedge', headless: true })

async function login(page, username, password) {
  await page.goto(`${baseUrl}/login`)
  const inputs = page.locator('input.el-input__inner')
  await inputs.nth(0).fill(username)
  await inputs.nth(1).fill(password)
  await page.locator('button[type="submit"]').click()
  await page.waitForURL((url) => !url.pathname.startsWith('/login'), { timeout: 10000 })
}

async function api(context, method, apiPath, body) {
  const response = await context.request.fetch(`${baseUrl}${apiPath}`, {
    method,
    headers: { 'Content-Type': 'application/json' },
    data: body === undefined ? undefined : JSON.stringify(body),
  })
  if (!response.ok()) {
    throw new Error(`${method} ${apiPath} -> ${response.status()} ${await response.text()}`)
  }
  const json = await response.json()
  if (json.code !== 0) {
    throw new Error(`${method} ${apiPath} -> ${JSON.stringify(json)}`)
  }
  return json.data
}

async function createCompletedOrder(consumerContext, merchantContext, addressId, skuId, tag) {
  const order = await api(consumerContext, 'POST', '/api/orders', {
    addressId,
    items: [{ skuId, quantity: 1 }],
    clientRequestId: `m3-ui-${tag}-${Date.now()}`,
  })
  await api(consumerContext, 'POST', `/api/orders/${order.orderNo}/pay`, { result: 'SUCCESS' })
  await api(merchantContext, 'POST', `/api/merchant/orders/${order.orderNo}/ship`, {
    logisticsCompany: '顺丰速运',
    logisticsNo: `SF-M3-${tag}`,
  })
  await api(consumerContext, 'POST', `/api/orders/${order.orderNo}/confirm`, {})
  return order.orderNo
}

const suffix = Date.now().toString().slice(-8)
const reviewContent = `M3 冒烟评价 ${suffix}：口味不错，包装完整。`
const productTitle = `M3冒烟轻食盒${suffix}`
const reporterUsername = `m3r${suffix}`
let reporterContext

try {
  // 消费者：已完成订单 → 评价
  const consumerContext = await browser.newContext({ viewport: { width: 1440, height: 1000 } })
  const consumer = await consumerContext.newPage()
  await login(consumer, 'consumer', 'Consumer@123')

  const merchantContext = await browser.newContext({ viewport: { width: 1440, height: 1000 } })
  const merchant = await merchantContext.newPage()
  await login(merchant, 'merchant', 'Merchant@123')

  const adminContext = await browser.newContext({ viewport: { width: 1440, height: 1000 } })
  const admin = await adminContext.newPage()
  await login(admin, 'admin', 'Admin@123')

  const product = await api(consumerContext, 'GET', '/api/products/1')
  const sku = product.skus.find((item) => item.stock >= 5)
  if (!sku) throw new Error('product 1 needs a SKU with stock')
  const address = (await api(consumerContext, 'GET', '/api/addresses'))[0]
  const orderNo = await createCompletedOrder(consumerContext, merchantContext, address.id, sku.id, 'review')

  await consumer.goto(`${baseUrl}/shop/orders`)
  const completedCard = consumer.locator('.order-card', { hasText: orderNo })
  await completedCard.getByRole('button', { name: '评价商品' }).waitFor({ timeout: 10000 })
  await completedCard.getByRole('button', { name: '评价商品' }).click()
  await consumer.waitForURL(/\/shop\/orders\//, { timeout: 10000 })
  const reviewDialog = consumer.locator('.el-dialog').last()
  await reviewDialog.locator('textarea').fill(reviewContent)
  await consumer.screenshot({ path: path.join(outDir, 'review-dialog.png'), fullPage: true })
  await reviewDialog.getByRole('button', { name: '发布评价' }).click()
  await consumer.getByText('已评价', { exact: true }).first().waitFor({ timeout: 10000 })
  await consumer.screenshot({ path: path.join(outDir, 'review-submitted.png'), fullPage: true })
  console.log('OK consumer review submitted')

  await consumer.goto(`${baseUrl}/shops/1/products/1`)
  await consumer.getByText(reviewContent).first().waitFor({ timeout: 10000 })
  await consumer.screenshot({ path: path.join(outDir, 'product-reviews.png'), fullPage: true })
  console.log('OK product reviews visible')

  // 商家：查看评价并回复
  await merchant.goto(`${baseUrl}/merchant/reviews`)
  const reviewCard = merchant.locator('.review-card', { hasText: reviewContent })
  await reviewCard.waitFor({ timeout: 10000 })
  await merchant.screenshot({ path: path.join(outDir, 'merchant-reviews.png'), fullPage: true })
  await reviewCard.getByRole('button', { name: '回复评价' }).click()
  const replyDialog = merchant.locator('.el-dialog').last()
  await replyDialog.locator('textarea').fill('感谢反馈，欢迎再次光临。')
  await replyDialog.getByRole('button', { name: '发布回复' }).click()
  await reviewCard.getByText('本店回复').waitFor({ timeout: 10000 })
  await merchant.screenshot({ path: path.join(outDir, 'merchant-replied.png'), fullPage: true })
  console.log('OK merchant replied')

  // 第二个消费者：举报评价
  reporterContext = await browser.newContext({ viewport: { width: 1440, height: 1000 } })
  const reporter = await reporterContext.newPage()
  await api(reporterContext, 'POST', '/api/auth/register', {
    username: reporterUsername,
    password: 'Passw0rd!',
    nickname: 'M3举报人',
    phone: '13900003333',
  })
  await reporter.goto(`${baseUrl}/shops/1/products/1`)
  const reporterReview = reporter.locator('.review-card', { hasText: reviewContent })
  await reporterReview.waitFor({ timeout: 10000 })
  await reporterReview.getByRole('button', { name: '举报评价' }).click()
  const promptBox = reporter.locator('.el-message-box')
  await promptBox.locator('textarea').fill('M3 冒烟举报：疑似广告内容')
  await reporter.screenshot({ path: path.join(outDir, 'report-dialog.png'), fullPage: true })
  await promptBox.getByRole('button', { name: '提交举报' }).click()
  await reporter.getByText('已举报', { exact: false }).first().waitFor({ timeout: 10000 })
  await reporter.screenshot({ path: path.join(outDir, 'report-submitted.png'), fullPage: true })
  console.log('OK report submitted')

  // 管理员：处理举报 → 隐藏评价
  await admin.goto(`${baseUrl}/admin/reviews`)
  await admin.getByRole('button', { name: '举报处理' }).click()
  const reportRow = admin.locator('.el-table__row', { hasText: reviewContent })
  await reportRow.waitFor({ timeout: 10000 })
  await admin.screenshot({ path: path.join(outDir, 'admin-reports.png'), fullPage: true })
  await reportRow.getByRole('button', { name: '隐藏评价' }).click()
  const handleBox = admin.locator('.el-message-box')
  await handleBox.locator('textarea').fill('冒烟测试：核实为广告内容')
  await handleBox.getByRole('button', { name: '隐藏评价' }).click()
  await admin.locator('.el-message--success', { hasText: '已隐藏评价' }).waitFor({ timeout: 10000 })
  await admin.screenshot({ path: path.join(outDir, 'admin-report-handled.png'), fullPage: true })
  console.log('OK admin hid review via report')

  // 游客：隐藏后不再展示
  const guestContext = await browser.newContext({ viewport: { width: 1440, height: 1000 } })
  const guest = await guestContext.newPage()
  await guest.goto(`${baseUrl}/shops/1/products/1`)
  await guest.locator('.review-section').waitFor({ timeout: 10000 })
  if ((await guest.locator('.review-card', { hasText: reviewContent }).count()) !== 0) {
    throw new Error('hidden review is still visible')
  }
  await guest.screenshot({ path: path.join(outDir, 'product-review-hidden.png'), fullPage: true })
  console.log('OK hidden review not visible')

  // 举报人：收到处理结果消息
  await reporter.goto(`${baseUrl}/shop/profile?tab=messages`)
  await reporter.getByText('举报处理结果', { exact: true }).first().waitFor({ timeout: 10000 })
  await reporter.screenshot({ path: path.join(outDir, 'consumer-messages.png'), fullPage: true })
  console.log('OK reporter message received')

  // 管理员：账号禁用 / 恢复
  await admin.goto(`${baseUrl}/admin/accounts`)
  const accountSearch = admin.locator('input[placeholder="搜索用户名或昵称"]')
  await accountSearch.fill(reporterUsername)
  await admin.getByRole('button', { name: '查询' }).click()
  const accountRow = admin.locator('.el-table__row', { hasText: reporterUsername })
  await accountRow.waitFor({ timeout: 10000 })
  await accountRow.getByRole('button', { name: '禁用账号' }).click()
  const disableDialog = admin.locator('.el-dialog').last()
  await disableDialog.locator('textarea').fill('冒烟测试：临时禁用')
  await disableDialog.getByRole('button', { name: '确认禁用' }).click()
  await accountRow.getByText('已禁用', { exact: true }).first().waitFor({ timeout: 10000 })
  await admin.screenshot({ path: path.join(outDir, 'admin-accounts.png'), fullPage: true })
  await accountRow.getByRole('button', { name: '恢复账号' }).click()
  const restoreDialog = admin.locator('.el-dialog').last()
  await restoreDialog.locator('textarea').fill('冒烟测试：恢复账号')
  await restoreDialog.getByRole('button', { name: '确认恢复' }).click()
  await accountRow.getByText('正常', { exact: true }).first().waitFor({ timeout: 10000 })
  console.log('OK admin disabled and restored account')

  // 管理员：新增分类
  await admin.goto(`${baseUrl}/admin/catalog`)
  await admin.getByRole('button', { name: '新增分类' }).click()
  const categoryDialog = admin.locator('.el-dialog').last()
  await categoryDialog.locator('input').first().fill(`M3冒烟分类${suffix}`)
  await categoryDialog.getByRole('button', { name: '保存' }).click()
  await admin.getByText('分类已新增', { exact: false }).first().waitFor({ timeout: 10000 })
  await admin.screenshot({ path: path.join(outDir, 'admin-catalog.png'), fullPage: true })
  console.log('OK admin created category')

  // 管理员：只读订单 / 售后与工作台、数据日志
  await admin.goto(`${baseUrl}/admin/orders`)
  await admin.getByText(orderNo).first().waitFor({ timeout: 10000 })
  await admin.screenshot({ path: path.join(outDir, 'admin-orders.png'), fullPage: true })
  await admin.goto(`${baseUrl}/admin/insights`)
  await admin.getByText('操作日志', { exact: true }).first().waitFor({ timeout: 10000 })
  await admin.locator('.el-table__row').first().waitFor({ timeout: 10000 })
  await admin.waitForTimeout(300)
  await admin.screenshot({ path: path.join(outDir, 'admin-insights.png'), fullPage: true })
  await admin.goto(`${baseUrl}/admin`)
  await admin.getByText('管理工作台', { exact: true }).first().waitFor({ timeout: 10000 })
  await admin.screenshot({ path: path.join(outDir, 'admin-dashboard.png'), fullPage: true })
  console.log('OK admin read-only pages')

  // 商家：商品新增 + 库存调整 + 消息中心
  await merchant.goto(`${baseUrl}/merchant/products`)
  await merchant.getByRole('button', { name: '新增商品' }).click()
  await merchant.waitForURL('**/merchant/products/new', { timeout: 10000 })
  await merchant.waitForFunction(() => {
    const selected = document.querySelector('.base-form .el-select .el-select__placeholder span')
    return !!selected && !!selected.textContent && !selected.textContent.includes('选择')
  }, null, { timeout: 10000 })
  const baseForm = merchant.locator('.base-form')
  await baseForm.locator('.el-form-item').filter({ hasText: '商品标题' }).locator('input').fill(productTitle)
  await baseForm.locator('.el-form-item').filter({ hasText: '副标题' }).locator('input').fill('M3 冒烟创建')
  const skuRow = merchant.locator('.sku-row').first()
  await skuRow.locator('.el-form-item').filter({ hasText: 'SKU 名称' }).locator('input').fill('标准份')
  await skuRow.locator('.el-form-item').filter({ hasText: '价格' }).locator('input').fill('25.00')
  await skuRow.locator('.el-input-number input').fill('8')
  await merchant.screenshot({ path: path.join(outDir, 'merchant-product-edit.png'), fullPage: true })
  await merchant.getByRole('button', { name: '创建商品' }).click()
  await merchant.waitForURL('**/merchant/products', { timeout: 10000 })
  await merchant.getByText(productTitle).first().waitFor({ timeout: 10000 })
  await merchant.screenshot({ path: path.join(outDir, 'merchant-products.png'), fullPage: true })
  console.log('OK merchant created product')

  await merchant.goto(`${baseUrl}/merchant/inventory`)
  const inventoryRow = merchant.locator('.el-table__row', { hasText: productTitle }).first()
  await inventoryRow.waitFor({ timeout: 10000 })
  await inventoryRow.getByRole('button', { name: '调整库存' }).click()
  const stockDialog = merchant.locator('.el-dialog').last()
  await stockDialog.locator('.el-input-number input').fill('15')
  await stockDialog.locator('textarea').fill('M3 冒烟盘点补货')
  await stockDialog.getByRole('button', { name: '确认调整' }).click()
  await merchant.getByText('库存已调整', { exact: false }).first().waitFor({ timeout: 10000 })
  await merchant.screenshot({ path: path.join(outDir, 'merchant-inventory.png'), fullPage: true })
  console.log('OK merchant adjusted stock')

  await merchant.goto(`${baseUrl}/merchant/messages`)
  await merchant.getByText('新订单待发货', { exact: true }).first().waitFor({ timeout: 10000 })
  await merchant.screenshot({ path: path.join(outDir, 'merchant-messages.png'), fullPage: true })
  console.log('OK merchant messages')

  await consumerContext.close()
  await merchantContext.close()
  await adminContext.close()
  await guestContext.close()
  await reporterContext.close()
} finally {
  await browser.close()
}
