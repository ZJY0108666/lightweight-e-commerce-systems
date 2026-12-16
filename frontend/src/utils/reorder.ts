import { ElMessage } from 'element-plus'
import { addCart } from '../api/cart'
import type { Order } from '../types'

interface CartHandle {
  notifyAdded: () => Promise<void>
  openDrawer: () => void
}

export async function reorderOrderItems(order: Order, cart: CartHandle): Promise<void> {
  if (!order.items.length) {
    ElMessage.warning('该订单没有可加购的商品')
    return
  }

  const results = await Promise.allSettled(
    order.items.map((item) => addCart(item.skuId, item.quantity)),
  )

  let addedCount = 0
  const skipped: string[] = []
  results.forEach((res, idx) => {
    const item = order.items[idx]
    if (res.status === 'fulfilled') {
      addedCount += 1
    } else if (item) {
      skipped.push(item.spuTitle)
    }
  })

  if (addedCount > 0) {
    await cart.notifyAdded()
    cart.openDrawer()
    if (skipped.length > 0) {
      ElMessage.warning(`已加购 ${addedCount} 道菜品，已跳过暂不可购项：${skipped.join('、')}`)
    } else {
      ElMessage.success(`已将 ${addedCount} 道菜品加入购物车`)
    }
  } else {
    ElMessage.warning(`该订单商品均已下架或库存不足：${skipped.join('、')}`)
  }
}
