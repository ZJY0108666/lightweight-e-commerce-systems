import { chromium } from 'playwright-core'
import { mkdir } from 'node:fs/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const here = path.dirname(fileURLToPath(import.meta.url))
const projectRoot = path.resolve(here, '..', '..')
const outDir = path.join(projectRoot, 'docs', 'm0')
const baseUrl = process.env.EC_BASE_URL ?? 'http://127.0.0.1:5173'

const accounts = [
  {
    username: 'consumer',
    password: 'Consumer@123',
    role: 'consumer',
    home: '/shop',
    title: '消费者工作台',
    other: '/admin',
  },
  {
    username: 'merchant',
    password: 'Merchant@123',
    role: 'merchant',
    home: '/merchant',
    title: '商家工作台',
    other: '/shop',
  },
  {
    username: 'admin',
    password: 'Admin@123',
    role: 'admin',
    home: '/admin',
    title: '管理工作台',
    other: '/merchant',
  },
]

await mkdir(outDir, { recursive: true })

const browser = await chromium.launch({ channel: 'msedge', headless: true })
try {
  const guestContext = await browser.newContext({ viewport: { width: 1440, height: 900 } })
  const guestPage = await guestContext.newPage()
  await guestPage.goto(`${baseUrl}/admin`)
  await guestPage.waitForURL('**/login**', { timeout: 10000 })
  await guestPage.screenshot({ path: path.join(outDir, 'login.png'), fullPage: true })
  console.log('OK guest redirected to /login')
  await guestContext.close()

  for (const account of accounts) {
    const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
    const page = await context.newPage()
    await page.goto(`${baseUrl}/login`)
    const inputs = page.locator('input.el-input__inner')
    await inputs.nth(0).fill(account.username)
    await inputs.nth(1).fill(account.password)
    await page.locator('button[type="submit"]').click()
    await page.waitForURL(`**${account.home}`, { timeout: 10000 })
    await page.getByRole('heading', { name: account.title }).waitFor({ timeout: 5000 })
    await page.screenshot({ path: path.join(outDir, `${account.role}.png`), fullPage: true })

    await page.goto(`${baseUrl}${account.other}`)
    await page.waitForURL(`**${account.home}`, { timeout: 10000 })
    console.log(`OK ${account.role}: login -> ${account.home}; cross-role blocked`)
    await context.close()
  }
} finally {
  await browser.close()
}
