import { chromium } from 'playwright-core'
import { mkdir } from 'node:fs/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const here = path.dirname(fileURLToPath(import.meta.url))
const projectRoot = path.resolve(here, '..', '..')
const outDir = path.join(projectRoot, 'docs', 'm2')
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

async function setupProductAndAddress(consumerContext) {
  const product = await api(consumerContext, 'GET', '/api/products/1')
  const skus = product.skus.filter((sku) => sku.stock >= 5)
  if (skus.length < 2) {
    throw new Error('product 1 needs two SKUs with stock')
  }
  const address = (await api(consumerContext, 'GET', '/api/addresses'))[0]
  return { product, mainSku: skus[0], altSku: skus[1], address }
}

async function createPaidOrder(consumerContext, addressId, skuId, tag) {
  const order = await api(consumerContext, 'POST', '/api/orders', {
    addressId,
    items: [{ skuId, quantity: 1 }],
    clientRequestId: `m2-ui-${tag}-${Date.now()}`,
  })
  await api(consumerContext, 'POST', `/api/orders/${order.orderNo}/pay`, { result: 'SUCCESS' })
  return order.orderNo
}

try {
  const consumerContext = await browser.newContext({ viewport: { width: 1440, height: 1000 } })
  const consumer = await consumerContext.newPage()
  await login(consumer, 'consumer', 'Consumer@123')

  const merchantContext = await browser.newContext({ viewport: { width: 1440, height: 1000 } })
  const merchant = await merchantContext.newPage()
  await login(merchant, 'merchant', 'Merchant@123')

  const { mainSku, altSku, address } = await setupProductAndAddress(consumerContext)

  // 1. 仅退款：待发货订单 -> UI 申请 -> 商家同意 -> 确认退款完成
  const onlyOrder = await createPaidOrder(consumerContext, address.id, mainSku.id, 'only')
  await consumer.goto(`${baseUrl}/shop/orders/${onlyOrder}`)
  await consumer.getByRole('button', { name: '申请售后' }).waitFor({ timeout: 10000 })
  await consumer.getByRole('button', { name: '申请售后' }).click()
  await consumer.locator('.type-card').first().click()
  await consumer.locator('.reason-field textarea').fill('UI 冒烟：待发货仅退款')
  await consumer.screenshot({ path: path.join(outDir, 'apply-only-refund.png'), fullPage: true })
  await consumer.getByRole('button', { name: '提交申请' }).click()
  await consumer.waitForURL('**/shop/after-sales/**', { timeout: 10000 })
  const onlySaleNo = new URL(consumer.url()).pathname.split('/').pop()
  await consumer.getByText('待商家审核', { exact: true }).first().waitFor({ timeout: 10000 })
  await consumer.screenshot({ path: path.join(outDir, 'after-sale-pending.png'), fullPage: true })

  await merchant.goto(`${baseUrl}/merchant/after-sales`)
  const onlyCard = merchant.locator('.sale-card', { hasText: onlySaleNo })
  await onlyCard.waitFor({ timeout: 10000 })
  await onlyCard.getByRole('button', { name: '同意' }).click()
  await merchant.locator('.sale-card', { hasText: onlySaleNo })
    .getByText('退款中', { exact: true }).first().waitFor({ timeout: 10000 })
  await merchant.screenshot({ path: path.join(outDir, 'merchant-after-sales.png'), fullPage: true })
  await merchant.locator('.sale-card', { hasText: onlySaleNo })
    .getByRole('button', { name: '确认退款完成' }).click()
  const refundBox = merchant.locator('.el-message-box')
  await refundBox.getByRole('button', { name: '完成退款' }).click()
  await merchant.locator('.sale-card', { hasText: onlySaleNo })
    .getByText('售后完成', { exact: true }).first().waitFor({ timeout: 10000 })
  await merchant.screenshot({ path: path.join(outDir, 'merchant-refund-completed.png'), fullPage: true })

  await consumer.goto(`${baseUrl}/shop/after-sales/${onlySaleNo}`)
  await consumer.getByText('售后完成', { exact: true }).first().waitFor({ timeout: 10000 })
  await consumer.goto(`${baseUrl}/shop/orders/${onlyOrder}`)
  await consumer.getByText('已退款', { exact: true }).first().waitFor({ timeout: 10000 })
  await consumer.screenshot({ path: path.join(outDir, 'order-refunded.png'), fullPage: true })
  console.log('OK only-refund UI flow -> refunded')

  // 2. 退货退款：已完成订单 -> UI 申请 -> 商家同意 -> UI 填退货物流 -> 商家收货 -> 退款完成
  const returnOrder = await createPaidOrder(consumerContext, address.id, mainSku.id, 'return')
  await api(merchantContext, 'POST', `/api/merchant/orders/${returnOrder}/ship`,
    { logisticsCompany: '顺丰速运', logisticsNo: 'SF-UI-SETUP' })
  await api(consumerContext, 'POST', `/api/orders/${returnOrder}/confirm`, {})
  await consumer.goto(`${baseUrl}/shop/orders/${returnOrder}`)
  await consumer.getByRole('button', { name: '申请售后' }).waitFor({ timeout: 10000 })
  await consumer.getByRole('button', { name: '申请售后' }).click()
  await consumer.locator('.type-card', { hasText: '退货退款' }).click()
  await consumer.locator('.reason-field textarea').fill('UI 冒烟：退货退款')
  await consumer.getByRole('button', { name: '提交申请' }).click()
  await consumer.waitForURL('**/shop/after-sales/**', { timeout: 10000 })
  const returnSaleNo = new URL(consumer.url()).pathname.split('/').pop()

  await merchant.goto(`${baseUrl}/merchant/after-sales`)
  const returnCard = merchant.locator('.sale-card', { hasText: returnSaleNo })
  await returnCard.waitFor({ timeout: 10000 })
  await returnCard.getByRole('button', { name: '同意' }).click()
  await merchant.locator('.sale-card', { hasText: returnSaleNo })
    .getByText('待买家退货', { exact: true }).first().waitFor({ timeout: 10000 })

  await consumer.goto(`${baseUrl}/shop/after-sales/${returnSaleNo}`)
  await consumer.locator('.return-form').waitFor({ timeout: 10000 })
  await consumer.locator('.return-form input').nth(0).fill('中通')
  await consumer.locator('.return-form input').nth(1).fill('ZT-UI-RETURN')
  await consumer.evaluate(() => window.scrollTo(0, 0))
  await consumer.waitForTimeout(200)
  await consumer.screenshot({ path: path.join(outDir, 'return-logistics.png'), fullPage: true })
  await consumer.getByRole('button', { name: '提交退货物流' }).click()
  await consumer.getByText('待商家收货', { exact: true }).first().waitFor({ timeout: 10000 })

  await merchant.goto(`${baseUrl}/merchant/after-sales`)
  await merchant.locator('.sale-card', { hasText: returnSaleNo })
    .getByRole('button', { name: '确认收到退货' }).click()
  const receiveBox = merchant.locator('.el-message-box')
  await receiveBox.getByRole('button', { name: '确认收货' }).click()
  await merchant.locator('.sale-card', { hasText: returnSaleNo })
    .getByText('退款中', { exact: true }).first().waitFor({ timeout: 10000 })
  await merchant.locator('.sale-card', { hasText: returnSaleNo })
    .getByRole('button', { name: '确认退款完成' }).click()
  const returnRefundBox = merchant.locator('.el-message-box')
  await returnRefundBox.getByRole('button', { name: '完成退款' }).click()
  await merchant.locator('.sale-card', { hasText: returnSaleNo })
    .getByText('售后完成', { exact: true }).first().waitFor({ timeout: 10000 })

  await consumer.goto(`${baseUrl}/shop/orders/${returnOrder}`)
  await consumer.getByText('已退款', { exact: true }).first().waitFor({ timeout: 10000 })
  await consumer.screenshot({ path: path.join(outDir, 'return-refunded.png'), fullPage: true })
  console.log('OK return-refund UI flow -> refunded')

  // 3. 换货：API 推进到待补发 -> 商家 UI 选换出 SKU 并补发
  const exchangeOrder = await createPaidOrder(consumerContext, address.id, mainSku.id, 'exchange')
  await api(merchantContext, 'POST', `/api/merchant/orders/${exchangeOrder}/ship`,
    { logisticsCompany: '顺丰速运', logisticsNo: 'SF-UI-EXCHANGE-SETUP' })
  await api(consumerContext, 'POST', `/api/orders/${exchangeOrder}/confirm`, {})
  const exchangeSale = await api(consumerContext, 'POST', `/api/orders/${exchangeOrder}/after-sales`,
    { type: 'EXCHANGE', reason: 'UI 冒烟：换货' })
  const exchangeSaleNo = exchangeSale.afterSaleNo
  await api(merchantContext, 'POST', `/api/merchant/after-sales/${exchangeSaleNo}/approve`, {})
  await api(consumerContext, 'POST', `/api/after-sales/${exchangeSaleNo}/return-logistics`,
    { logisticsCompany: '圆通', logisticsNo: 'YT-UI-EXCHANGE' })
  await api(merchantContext, 'POST', `/api/merchant/after-sales/${exchangeSaleNo}/receive`, {})

  await merchant.goto(`${baseUrl}/merchant/after-sales`)
  const exchangeCard = merchant.locator('.sale-card', { hasText: exchangeSaleNo })
  await exchangeCard.waitFor({ timeout: 10000 })
  await exchangeCard.getByRole('button', { name: '换货补发' }).click()
  const reshipDialog = merchant.locator('.el-dialog').last()
  await reshipDialog.locator('.el-select').click()
  await merchant.locator('.el-select-dropdown__item', { hasText: altSku.name }).first().click()
  await reshipDialog.locator('.el-form-item').nth(2).locator('input').fill('顺丰速运')
  await reshipDialog.locator('.el-form-item').nth(3).locator('input').fill('SF-UI-EXCHANGE')
  await merchant.screenshot({ path: path.join(outDir, 'reship-dialog.png'), fullPage: true })
  await reshipDialog.getByRole('button', { name: '确认补发' }).click()
  await merchant.locator('.sale-card', { hasText: exchangeSaleNo })
    .getByText('售后完成', { exact: true }).first().waitFor({ timeout: 10000 })
  await merchant.screenshot({ path: path.join(outDir, 'exchange-completed.png'), fullPage: true })
  await consumer.goto(`${baseUrl}/shop/orders/${exchangeOrder}`)
  await consumer.getByText('已完成', { exact: true }).first().waitFor({ timeout: 10000 })
  console.log('OK exchange UI flow -> completed')

  await consumerContext.close()
  await merchantContext.close()
} finally {
  await browser.close()
}
