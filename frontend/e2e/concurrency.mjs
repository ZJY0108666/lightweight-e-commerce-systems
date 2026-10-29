import { request } from 'playwright-core'
import { mkdir, writeFile } from 'node:fs/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const here = path.dirname(fileURLToPath(import.meta.url))
const projectRoot = path.resolve(here, '..', '..')
const outDir = path.join(projectRoot, 'docs', 'm4')
const baseUrl = process.env.EC_API_URL ?? 'http://127.0.0.1:8081'
const USERS = Number(process.env.EC_CONCURRENCY ?? 50)
const INITIAL_STOCK = 10
const suffix = Date.now().toString().slice(-7)
await mkdir(outDir, { recursive: true })

function percentile(values, p) {
  if (values.length === 0) return 0
  const sorted = [...values].sort((a, b) => a - b)
  const index = Math.min(sorted.length - 1, Math.ceil((p / 100) * sorted.length) - 1)
  return sorted[index]
}

async function timed(fn) {
  const start = performance.now()
  const result = await fn()
  return { result, ms: performance.now() - start }
}

async function jsonOrThrow(response, label) {
  const text = await response.text()
  let body
  try {
    body = JSON.parse(text)
  } catch {
    throw new Error(`${label}: invalid JSON ${response.status()} ${text.slice(0, 200)}`)
  }
  if (!response.ok() || body.code !== 0) {
    throw new Error(`${label}: ${response.status()} ${text.slice(0, 300)}`)
  }
  return body.data
}

const merchant = await request.newContext({ baseURL: baseUrl })
const product = await jsonOrThrow(await merchant.get('/api/products/1'), 'product')
const sku = product.skus.find((item) => item.stock >= 5)
if (!sku) throw new Error('product 1 has no SKU with stock')
await jsonOrThrow(await merchant.post('/api/auth/login', {
  data: { username: 'merchant', password: 'Merchant@123' },
}), 'merchant login')
await jsonOrThrow(await merchant.post(`/api/merchant/inventory/${sku.id}/stock`, {
  data: { stock: INITIAL_STOCK, reason: 'M4 并发测试准备库存' },
}), 'stock prepare')

// 50 并发读：公开商品列表与商品详情
const readTasks = []
for (let i = 0; i < USERS; i++) {
  const url = i % 2 === 0 ? '/api/products?page=1&size=12' : '/api/products/1'
  readTasks.push(timed(async () => {
    const response = await fetch(`${baseUrl}${url}`)
    return response.status
  }))
}
const readResults = await Promise.all(readTasks)
const readTimes = readResults.map((item) => item.ms)
const readErrors = readResults.filter((item) => item.result !== 200).length

// 注册 50 个并发消费者（每个独立 cookie）
const consumers = []
for (let i = 0; i < USERS; i++) {
  const context = await request.newContext({ baseURL: baseUrl })
  const username = `m4c${suffix}${String(i).padStart(2, '0')}`
  await jsonOrThrow(await context.post('/api/auth/register', {
    data: {
      username,
      password: 'Passw0rd!',
      nickname: `并发用户${i}`,
      phone: `139${String(i).padStart(8, '0')}`,
    },
  }), `register ${username}`)
  const address = await jsonOrThrow(await context.post('/api/addresses', {
    data: {
      receiver: `并发用户${i}`,
      phone: `139${String(i).padStart(8, '0')}`,
      addressLine: `M4 并发测试路 ${i} 号`,
      isDefault: true,
    },
  }), `address ${username}`)
  consumers.push({ context, addressId: address.id, username })
}
console.log(`registered ${consumers.length} consumers`)

// 并发创建 50 笔订单（写入计时）
const orderTasks = consumers.map((consumer) =>
  timed(async () => {
    const response = await consumer.context.post('/api/orders', {
      data: {
        addressId: consumer.addressId,
        items: [{ skuId: sku.id, quantity: 1 }],
        clientRequestId: `m4-conc-${suffix}-${consumer.username}`,
      },
    })
    let body = null
    try { body = await response.json() } catch { /* ignore */ }
    return { ok: response.ok(), status: response.status(), orderNo: body?.data?.orderNo }
  })
)
const orderResults = await Promise.all(orderTasks)
const orderTimes = orderResults.map((item) => item.ms)
const orderFailures = orderResults.filter((item) => !item.result.ok)
const orders = orderResults.map((item) => item.result).filter((item) => item.ok)

// 并发支付：库存 10，应有 10 笔成功，其余因库存不足被拒绝
const payTasks = consumers.map((consumer, index) => {
  const order = orderResults[index].result
  return timed(async () => {
    if (!order.ok) return { ok: false, status: order.status, skipped: true }
    const response = await consumer.context.post(`/api/orders/${order.orderNo}/pay`, {
      data: { result: 'SUCCESS' },
    })
    let body = null
    try { body = await response.json() } catch { /* ignore */ }
    return { ok: response.ok(), status: response.status(), body }
  })
})
const payResults = await Promise.all(payTasks)
const payTimes = payResults.map((item) => item.ms)
const paySuccess = payResults.filter((item) => item.result.ok).length
const payFailed = payResults.filter((item) => !item.result.ok).length

const finalProduct = await jsonOrThrow(await merchant.get('/api/products/1'), 'final product')
const finalSku = finalProduct.skus.find((item) => item.id === sku.id)
await jsonOrThrow(await merchant.post(`/api/merchant/inventory/${sku.id}/stock`, {
  data: { stock: sku.stock, reason: 'M4 并发测试恢复演示库存' },
}), 'stock restore')

const result = {
  baseUrl,
  users: USERS,
  initialStock: INITIAL_STOCK,
  reads: {
    requests: readTimes.length,
    errors: readErrors,
    p50Ms: Math.round(percentile(readTimes, 50)),
    p95Ms: Math.round(percentile(readTimes, 95)),
    maxMs: Math.round(Math.max(...readTimes)),
  },
  orderWrites: {
    requests: orderTimes.length,
    failures: orderFailures.length,
    p50Ms: Math.round(percentile(orderTimes, 50)),
    p95Ms: Math.round(percentile(orderTimes, 95)),
    maxMs: Math.round(Math.max(...orderTimes)),
  },
  paymentWrites: {
    requests: payTimes.length,
    success: paySuccess,
    failed: payFailed,
    p50Ms: Math.round(percentile(payTimes, 50)),
    p95Ms: Math.round(percentile(payTimes, 95)),
    maxMs: Math.round(Math.max(...payTimes)),
    statuses: payResults.reduce((acc, item) => {
      const key = String(item.result.status)
      acc[key] = (acc[key] ?? 0) + 1
      return acc
    }, {}),
  },
  stock: { before: INITIAL_STOCK, after: finalSku?.stock, notNegative: (finalSku?.stock ?? -1) >= 0 },
  createdAt: new Date().toISOString(),
}
console.log(JSON.stringify(result, null, 2))
await writeFile(path.join(outDir, 'concurrency-results.json'), JSON.stringify(result, null, 2))
await merchant.dispose()
for (const consumer of consumers) await consumer.context.dispose()
