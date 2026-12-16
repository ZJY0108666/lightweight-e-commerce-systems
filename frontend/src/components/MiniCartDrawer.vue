<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { Delete, ShoppingBag, ShoppingCart } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import SafeImage from './SafeImage.vue'
import { fetchCart, removeCart, updateCart } from '../api/cart'
import { useAuthStore } from '../stores/auth'
import { useCartStore } from '../stores/cart'
import type { CartItem } from '../types'
import { formatPrice } from '../utils/format'
import { shopPath } from '../utils/shopRoute'

interface ShopGroup {
  shopId: number
  shopName: string
  shopActive: boolean
  items: CartItem[]
}

const router = useRouter()
const auth = useAuthStore()
const cart = useCartStore()

const items = ref<CartItem[]>([])
const loading = ref(false)
const busyId = ref<number | null>(null)

watch(
  () => cart.drawerOpen,
  (open) => {
    if (open) {
      load()
    }
  },
)

const groups = computed<ShopGroup[]>(() => {
  const byShop = new Map<number, ShopGroup>()
  for (const item of items.value) {
    const group = byShop.get(item.shopId) ?? {
      shopId: item.shopId,
      shopName: item.shopName,
      shopActive: item.shopActive,
      items: [],
    }
    group.items.push(item)
    group.shopActive = group.shopActive && item.shopActive
    byShop.set(item.shopId, group)
  }
  return [...byShop.values()]
})

function isSelectable(item: CartItem): boolean {
  return item.valid && item.stock > 0 && item.stock >= item.quantity
}

const selectableItems = computed(() => items.value.filter(isSelectable))

const totalCents = computed(() =>
  selectableItems.value.reduce((sum, item) => sum + item.priceCents * item.quantity, 0),
)

const totalCalories = computed(() =>
  selectableItems.value.reduce((sum, item) => sum + (item.calories ?? 0) * item.quantity, 0),
)

const totalQuantity = computed(() =>
  items.value.reduce((sum, item) => sum + item.quantity, 0),
)

async function load() {
  if (!auth.user || auth.user.role !== 'CONSUMER') {
    items.value = []
    return
  }
  loading.value = true
  try {
    items.value = await fetchCart()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '购物车加载失败')
  } finally {
    loading.value = false
  }
}

async function onChangeQty(item: CartItem, value: unknown) {
  const next = Number(value)
  if (!Number.isFinite(next) || next < 1 || next === item.quantity) return
  busyId.value = item.id
  try {
    const updated = await updateCart(item.id, next)
    Object.assign(item, updated)
    await cart.refresh()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '数量更新失败')
    await load()
  } finally {
    busyId.value = null
  }
}

async function onRemove(item: CartItem) {
  busyId.value = item.id
  try {
    await removeCart(item.id)
    items.value = items.value.filter((row) => row.id !== item.id)
    await cart.refresh()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '移除失败')
  } finally {
    busyId.value = null
  }
}

function goFullCart() {
  cart.closeDrawer()
  router.push('/shop/cart')
}

function checkoutGroup(group: ShopGroup) {
  const validIds = group.items.filter(isSelectable).map((item) => item.id)
  if (validIds.length === 0) {
    ElMessage.warning('该店铺暂无可结算商品')
    return
  }
  cart.closeDrawer()
  router.push({ name: 'shop-checkout', query: { ids: validIds.join(',') } })
}

function goCheckout() {
  const validGroups = groups.value.filter((g) => g.items.some(isSelectable))
  if (validGroups.length === 0) {
    ElMessage.warning('暂无可结算的商品')
    return
  }
  if (validGroups.length === 1) {
    const singleGroup = validGroups[0]
    if (singleGroup) {
      checkoutGroup(singleGroup)
    }
    return
  }
  ElMessage.info('包含多家店铺商品，请在完整购物车内按店结算')
  goFullCart()
}

function visitShop(shopId: number) {
  cart.closeDrawer()
  router.push(shopPath(shopId))
}
</script>

<template>
  <el-drawer
    :model-value="cart.drawerOpen"
    class="mini-cart-drawer"
    size="420px"
    append-to-body
    @update:model-value="cart.drawerOpen = $event"
  >
    <template #header>
      <div class="drawer-head">
        <span class="drawer-icon"><el-icon><ShoppingCart /></el-icon></span>
        <div>
          <strong>我的餐袋</strong>
          <small class="tabular-nums">共 {{ totalQuantity }} 份菜品</small>
        </div>
      </div>
    </template>

    <div v-loading="loading" class="drawer-body">
      <div v-if="!loading && items.length === 0" class="drawer-empty">
        <el-empty description="餐袋还是空的，挑几道轻食吧" :image-size="76">
          <el-button type="primary" plain @click="cart.closeDrawer()">继续逛逛</el-button>
        </el-empty>
      </div>

      <div v-else class="group-list">
        <section v-for="group in groups" :key="group.shopId" class="shop-group">
          <header class="group-head">
            <button type="button" class="shop-name-btn" @click="visitShop(group.shopId)">
              {{ group.shopName }}
            </button>
            <el-button
              v-if="groups.length > 1 && group.items.some(isSelectable)"
              size="small"
              type="primary"
              link
              @click="checkoutGroup(group)"
            >
              结算本店 →
            </el-button>
          </header>

          <div class="group-items">
            <div v-for="item in group.items" :key="item.id" class="mini-item" :class="{ invalid: !item.valid }">
              <SafeImage :src="item.mainImage" :alt="item.spuTitle" />
              <div class="item-info">
                <strong>{{ item.spuTitle }}</strong>
                <span class="sku-label">
                  {{ item.skuName }}
                  <em v-if="item.calories && item.calories > 0" class="tabular-nums">
                    · {{ item.calories * item.quantity }} kcal
                  </em>
                </span>
                <span v-if="!item.valid" class="invalid-reason">{{ item.invalidReason || '暂不可购' }}</span>
                <div class="item-controls">
                  <span class="item-price tabular-nums">{{ formatPrice(item.priceCents) }}</span>
                  <div class="stepper-wrap">
                    <el-input-number
                      :model-value="item.quantity"
                      :min="1"
                      :max="Math.max(1, Math.min(99, item.stock))"
                      size="small"
                      :disabled="!item.valid || busyId === item.id"
                      @change="onChangeQty(item, $event)"
                    />
                    <el-button
                      text
                      type="danger"
                      size="small"
                      :disabled="busyId === item.id"
                      aria-label="移除商品"
                      @click="onRemove(item)"
                    >
                      <el-icon><Delete /></el-icon>
                    </el-button>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </section>
      </div>
    </div>

    <template #footer>
      <div class="drawer-footer">
        <div class="summary-line">
          <div class="summary-metric">
            <span>预估热量</span>
            <strong class="tabular-nums cal-val">{{ totalCalories }} kcal</strong>
          </div>
          <div class="summary-metric right">
            <span>商品合计</span>
            <strong class="tabular-nums price-val">{{ formatPrice(totalCents) }}</strong>
          </div>
        </div>
        <div class="footer-actions">
          <el-button plain @click="goFullCart">查看完整购物车</el-button>
          <el-button
            type="primary"
            :disabled="selectableItems.length === 0 || busyId !== null"
            @click="goCheckout"
          >
            <el-icon><ShoppingBag /></el-icon>
            去结算
          </el-button>
        </div>
      </div>
    </template>
  </el-drawer>
</template>

<style scoped>
.drawer-head {
  display: flex;
  align-items: center;
  gap: 10px;
}

.drawer-icon {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  color: var(--brand-deep);
  background: #e8f3ee;
  border-radius: 10px;
}

.drawer-head strong {
  display: block;
  font-family: var(--font-serif);
  font-size: 17px;
  color: var(--ink);
}

.drawer-head small {
  font-size: 12px;
  color: var(--muted);
}

.drawer-body {
  min-height: 200px;
}

.drawer-empty {
  padding: 28px 0;
}

.group-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.shop-group {
  overflow: hidden;
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-xs);
}

.group-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 14px;
  background: var(--surface-tint);
  border-bottom: 1px solid rgba(21, 77, 64, 0.08);
}

.shop-name-btn {
  padding: 0;
  font: inherit;
  font-size: 13px;
  font-weight: 600;
  color: var(--brand-deep);
  background: transparent;
  border: 0;
  cursor: pointer;
}

.group-items {
  display: flex;
  flex-direction: column;
}

.mini-item {
  display: flex;
  gap: 12px;
  padding: 12px 14px;
  border-bottom: 1px solid rgba(21, 77, 64, 0.06);
}

.mini-item:last-child {
  border-bottom: 0;
}

.mini-item.invalid {
  opacity: 0.6;
}

.mini-item :deep(img) {
  width: 58px;
  height: 58px;
  flex: 0 0 auto;
  object-fit: cover;
  border-radius: 10px;
  background: #eae4d7;
}

.item-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.item-info strong {
  overflow: hidden;
  font-size: 13px;
  color: var(--ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.sku-label {
  font-size: 12px;
  color: var(--muted);
}

.sku-label em {
  font-style: normal;
  color: var(--brand-deep);
}

.invalid-reason {
  font-size: 11px;
  color: #b45b25;
}

.item-controls {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 4px;
}

.item-price {
  font-size: 14px;
  font-weight: 700;
  color: var(--accent);
}

.stepper-wrap {
  display: inline-flex;
  align-items: center;
  gap: 2px;
}

.stepper-wrap :deep(.el-input-number--small) {
  width: 92px;
}

.drawer-footer {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.summary-line {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  padding: 10px 14px;
  background: var(--surface-tint);
  border-radius: 12px;
}

.summary-metric {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.summary-metric.right {
  text-align: right;
}

.summary-metric span {
  font-size: 11px;
  color: var(--muted);
}

.cal-val {
  font-size: 15px;
  color: var(--brand-deep);
}

.price-val {
  font-size: 20px;
  color: var(--accent);
}

.footer-actions {
  display: grid;
  grid-template-columns: 1fr 1.1fr;
  gap: 10px;
}

.footer-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}
</style>

<style>
.mini-cart-drawer.el-drawer {
  max-width: 100vw;
  background: rgba(246, 243, 234, 0.92);
  backdrop-filter: blur(18px);
  -webkit-backdrop-filter: blur(18px);
}

.mini-cart-drawer .el-drawer__header {
  margin-bottom: 0;
  padding: 18px 20px;
  border-bottom: 1px solid rgba(21, 77, 64, 0.08);
}

.mini-cart-drawer .el-drawer__body {
  padding: 16px 20px;
}

.mini-cart-drawer .el-drawer__footer {
  padding: 14px 20px calc(16px + env(safe-area-inset-bottom));
  background: rgba(255, 255, 255, 0.84);
  border-top: 1px solid rgba(21, 77, 64, 0.08);
}
</style>
