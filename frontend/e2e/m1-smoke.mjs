import { chromium } from 'playwright-core'
import { mkdir } from 'node:fs/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const here = path.dirname(fileURLToPath(import.meta.url))
const projectRoot = path.resolve(here, '..', '..')
const outDir = path.join(projectRoot, 'docs', 'm1')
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

async function clearCart(page) {
  const result = await page.evaluate(async () => {
    const response = await fetch('/api/cart')
    return response.json()
  })
  for (const item of result.data ?? []) {
    await page.evaluate(async (id) => {
      await fetch(`/api/cart/${id}`, { method: 'DELETE' })
    }, item.id)
  }
}

try {
  // 1. 游客可以浏览公开商品，但加购会要求登录
  const guestContext = await browser.newContext({ viewport: { width: 1440, height: 960 } })
  const guest = await guestContext.newPage()
  await guest.goto(`${baseUrl}/shop`)
  await guest.getByRole('heading', { name: '轻食小铺' }).waitFor({ timeout: 10000 })
  await guest.locator('.product-card').first().waitFor({ timeout: 10000 })
  await guest.waitForTimeout(300)
  await guest.screenshot({ path: path.join(outDir, 'home.png'), fullPage: true })
  await guest.locator('.product-card').first().click()
  await guest.waitForURL('**/shops/1/products/**')
  await guest.getByRole('button', { name: '加入购物车' }).click()
  await guest.waitForURL('**/login**')
  console.log('OK guest can browse; add-to-cart redirects to login')
  await guestContext.close()

  // 2. 消费者：登录 -> 加购 -> 结算 -> 确认支付
  const consumerContext = await browser.newContext({ viewport: { width: 1440, height: 960 } })
  const consumer = await consumerContext.newPage()
  await login(consumer, 'consumer', 'Consumer@123')
  await clearCart(consumer)
  await consumer.goto(`${baseUrl}/shops/1/products`)
  await consumer.locator('.product-card').first().waitFor({ timeout: 10000 })
  await consumer.locator('.product-card').first().click()
  await consumer.waitForURL('**/shops/1/products/**')
  await consumer.locator('.info-panel h1').waitFor({ timeout: 10000 })
  await consumer.waitForTimeout(300)
  await consumer.screenshot({ path: path.join(outDir, 'product.png'), fullPage: true })
  await consumer.getByRole('button', { name: '加入购物车' }).click()
  await consumer.waitForTimeout(500)

  await consumer.goto(`${baseUrl}/shop/cart`)
  await consumer.locator('.cart-row').first().waitFor({ timeout: 10000 })
  await consumer.locator('.title-link').first().waitFor({ timeout: 10000 })
  await consumer.waitForTimeout(300)
  await consumer.screenshot({ path: path.join(outDir, 'cart.png'), fullPage: true })
  await consumer.getByRole('button', { name: '去结算' }).click()
  await consumer.waitForURL('**/shop/checkout**')
  await consumer.locator('.address-card').first().waitFor({ timeout: 10000 })
  await consumer.locator('.address-card').first().click()
  await consumer.screenshot({ path: path.join(outDir, 'checkout.png'), fullPage: true })
  await consumer.getByRole('button', { name: '提交订单并去支付' }).click()
  await consumer.waitForURL('**/shop/pay/**', { timeout: 10000 })
  await consumer.getByRole('button', { name: '确认支付' }).click()
  await consumer.getByText('支付成功', { exact: true }).first().waitFor({ timeout: 10000 })
  await consumer.screenshot({ path: path.join(outDir, 'pay-success.png'), fullPage: true })

  const orderNo = new URL(consumer.url()).pathname.split('/').pop()
  if (!orderNo) throw new Error('missing orderNo in pay URL')
  await consumer.getByRole('button', { name: '查看订单详情' }).click()
  await consumer.waitForURL(`**/shop/orders/${orderNo}`)
  await consumer.getByText('待发货', { exact: true }).first().waitFor({ timeout: 10000 })
  console.log(`OK consumer paid order ${orderNo}`)

  // 3. 商家：登录 -> 经营概览 -> 本店订单 -> 发货
  const merchantContext = await browser.newContext({ viewport: { width: 1440, height: 960 } })
  const merchant = await merchantContext.newPage()
  await login(merchant, 'merchant', 'Merchant@123')
  await merchant.waitForURL('**/merchant/overview')
  await merchant.getByRole('link', { name: '订单', exact: true }).click()
  await merchant.waitForURL('**/merchant/orders')
  const merchantCard = merchant.locator('.order-card', { hasText: orderNo })
  await merchantCard.waitFor({ timeout: 10000 })
  await merchant.screenshot({ path: path.join(outDir, 'merchant-orders.png'), fullPage: true })
  await merchantCard.getByRole('button', { name: '发货' }).click()
  const shipDialog = merchant.locator('.el-dialog').last()
  await shipDialog.locator('input').nth(1).fill('SF-M1-SMOKE-001')
  await shipDialog.getByRole('button', { name: '确认发货' }).click()
  await merchant.locator('.order-card', { hasText: orderNo }).getByText('待收货').first().waitFor({
    timeout: 10000,
  })
  console.log('OK merchant shipped order')

  // 4. 消费者：确认收货 -> 已完成
  await consumer.goto(`${baseUrl}/shop/orders/${orderNo}`)
  await consumer.getByRole('button', { name: '确认收货' }).click()
  const confirmBox = consumer.locator('.el-message-box')
  await confirmBox.getByRole('button', { name: '确认收货' }).click()
  await confirmBox.waitFor({ state: 'hidden', timeout: 10000 }).catch(() => {})
  await consumer.getByText('已完成', { exact: true }).first().waitFor({ timeout: 10000 })
  await consumer.waitForTimeout(300)
  await consumer.screenshot({ path: path.join(outDir, 'order-completed.png'), fullPage: true })
  console.log('OK consumer confirmed receipt; order completed')

  await consumerContext.close()
  await merchantContext.close()

  // 5. 消费者自助注册（独立账号，不影响演示账号）
  const registerContext = await browser.newContext({ viewport: { width: 1440, height: 960 } })
  const registerPage = await registerContext.newPage()
  await registerPage.goto(`${baseUrl}/login`)
  await registerPage.getByRole('button', { name: '注册消费者账号' }).click()
  const registerDialog = registerPage.locator('.el-dialog').last()
  const suffix = Date.now().toString().slice(-8)
  const registerInputs = registerDialog.locator('input.el-input__inner')
  await registerInputs.nth(0).fill(`smoke_${suffix}`)
  await registerInputs.nth(1).fill('冒烟用户')
  await registerInputs.nth(2).fill('13900001111')
  await registerInputs.nth(3).fill('Smoke@123')
  await registerInputs.nth(4).fill('Smoke@123')
  await registerDialog.getByRole('button', { name: '注册并登录' }).click()
  await registerPage.waitForURL('**/shops', { timeout: 10000 })
  await registerPage.getByText('冒烟用户').first().waitFor({ timeout: 10000 })
  await registerPage.screenshot({ path: path.join(outDir, 'register-success.png'), fullPage: true })
  console.log(`OK consumer registration -> ${registerPage.url()}`)
  await registerContext.close()
} finally {
  await browser.close()
}
