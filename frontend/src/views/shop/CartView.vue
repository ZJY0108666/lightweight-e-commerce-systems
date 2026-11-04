<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, ShoppingCart } from '@element-plus/icons-vue'
import { fetchCart, removeCart, updateCart } from '../../api/cart'
import { useCartStore } from '../../stores/cart'
import type { CartItem } from '../../types'
import { formatPrice } from '../../utils/format'
import { shopPath, shopProductPath } from '../../utils/shopRoute'

const router = useRouter()
const cartStore = useCartStore()

const items = ref<CartItem[]>([])
const loading = ref(false)

interface ShopGroup {
  shopId: number
  shopName: string
  shopActive: boolean
  items: CartItem[]
}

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

function selectable(item: CartItem): boolean {
  return item.valid && item.stock > 0 && item.stock >= item.quantity
}

function groupSelectable(group: ShopGroup): CartItem[] {
  return group.items.filter(selectable)
}

function groupTotal(group: ShopGroup): number {
  return groupSelectable(group).reduce((sum, item) => sum + item.priceCents * item.quantity, 0)
}

onMounted(load)

async function load() {
  loading.value = true
  try {
    items.value = await fetchCart()
    await cartStore.refresh()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '购物车加载失败')
  } finally {
    loading.value = false
  }
}

async function changeQuantity(item: CartItem, value: unknown) {
  const quantity = Number(value)
  if (!Number.isFinite(quantity) || quantity < 1 || quantity === item.quantity) return
  try {
    const updated = await updateCart(item.id, quantity)
    Object.assign(item, updated)
    await cartStore.refresh()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '数量修改失败')
    await load()
  }
}

async function remove(item: CartItem) {
  try {
    await ElMessageBox.confirm(`确定移除「${item.spuTitle}」吗？`, '移除商品', {
      type: 'warning',
      confirmButtonText: '移除',
      cancelButtonText: '保留',
    })
    await removeCart(item.id)
    ElMessage.success('已移除')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error instanceof Error ? error.message : '移除失败')
    }
  }
}

function checkoutGroup(group: ShopGroup) {
  const selectableItems = groupSelectable(group)
  if (selectableItems.length === 0) {
    ElMessage.warning('该店铺没有可结算的商品')
    return
  }
  if (selectableItems.length !== group.items.length) {
    ElMessage.warning('已跳过失效或库存不足的商品')
  }
  router.push({
    name: 'shop-checkout',
    query: { ids: selectableItems.map((item) => item.id).join(',') },
  })
}
</script>

<template>
  <div class="cart-page" v-loading="loading">
    <header class="page-heading">
      <div>
        <p class="eyebrow">YOUR CART</p>
        <h1>购物车</h1>
        <p class="heading-sub">不同店铺分别结算；购物车不锁定价格和库存。</p>
      </div>
      <el-button text @click="router.push('/shops')">继续逛店铺</el-button>
    </header>

    <el-empty v-if="!loading && items.length === 0" description="购物车还是空的">
      <el-button type="primary" @click="router.push('/shops')">
        <el-icon><ShoppingCart /></el-icon>
        去逛逛
      </el-button>
    </el-empty>

    <template v-else>
      <section v-for="group in groups" :key="group.shopId" class="shop-group">
      <header class="group-head">
        <div class="group-title">
          <RouterLink :to="shopPath(group.shopId)" class="shop-link">
            {{ group.shopName }}
          </RouterLink>
          <el-tag v-if="!group.shopActive" size="small" type="info" effect="plain">
            店铺已停用
          </el-tag>
          <el-tag v-else size="small" type="success" effect="plain">营业中</el-tag>
        </div>
        <span class="group-count">{{ group.items.length }} 件商品</span>
      </header>

      <div class="cart-list">
        <div
          v-for="item in group.items"
          :key="item.id"
          class="cart-row"
          :class="{ invalid: !selectable(item) }"
        >
          <div class="product-cell">
            <img :src="item.mainImage" :alt="item.spuTitle" />
            <div class="product-text">
              <button
                type="button"
                class="title-link"
                @click="router.push(shopProductPath(item.shopId, item.spuId))"
              >
                {{ item.spuTitle }}
              </button>
              <span class="sku-name">{{ item.skuName }}</span>
              <el-tag v-if="!item.valid" size="small" type="info" effect="plain">
                {{ item.invalidReason || '已失效' }}
              </el-tag>
              <el-tag v-else-if="item.stock <= 0" size="small" type="danger" effect="plain">已售罄</el-tag>
              <el-tag
                v-else-if="item.quantity > item.stock"
                size="small"
                type="warning"
                effect="plain"
              >
                库存仅剩 {{ item.stock }} 件
              </el-tag>
            </div>
          </div>

          <span class="unit-price">{{ formatPrice(item.priceCents) }}</span>

          <div class="quantity-cell">
            <el-input-number
              :model-value="item.quantity"
              :min="1"
              :max="Math.min(99, Math.max(1, item.stock))"
              :disabled="!selectable(item)"
              size="small"
              @change="changeQuantity(item, $event)"
            />
          </div>

          <span class="subtotal">{{ formatPrice(item.priceCents * item.quantity) }}</span>

          <el-button text type="danger" class="remove-button" @click="remove(item)">
            <el-icon><Delete /></el-icon>
          </el-button>
        </div>
      </div>

      <footer class="group-footer">
        <span class="group-total">
          本店小计 <strong>{{ formatPrice(groupTotal(group)) }}</strong>
        </span>
        <el-button
          type="primary"
          size="large"
          :disabled="groupSelectable(group).length === 0"
          @click="checkoutGroup(group)"
        >
          去结算
        </el-button>
      </footer>
      </section>
    </template>
  </div>
</template>

<style scoped>
.cart-page {
  display: flex;
  flex-direction: column;
  gap: 22px;
}

.page-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
}

.eyebrow {
  margin: 0 0 10px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.page-heading h1 {
  margin: 0;
  font-size: clamp(30px, 4vw, 44px);
  letter-spacing: -0.03em;
}

.heading-sub {
  margin: 12px 0 0;
  font-size: 13px;
  color: var(--muted);
}

.shop-group {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 18px;
  background: rgba(255, 255, 255, 0.42);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.group-head,
.group-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.group-title {
  display: flex;
  align-items: center;
  gap: 10px;
}

.shop-link {
  font-size: 17px;
  font-weight: 700;
  color: var(--ink);
  text-decoration: none;
}

.shop-link:hover {
  color: var(--brand);
}

.group-count {
  font-size: 12px;
  color: var(--muted);
}

.cart-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.cart-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 96px 132px 96px 42px;
  align-items: center;
  gap: 14px;
  padding: 14px 16px;
  font-size: 14px;
  line-height: 1.5;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--line);
  border-radius: 14px;
  transition: border-color 0.18s ease;
}

.cart-row:hover {
  border-color: #c9d8d2;
}

.cart-row.invalid {
  opacity: 0.62;
}

.product-cell {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}

.product-cell img {
  width: 82px;
  height: 66px;
  object-fit: cover;
  border-radius: 10px;
  background: #e8e1d3;
}

.product-text {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 5px;
  min-width: 0;
}

.title-link {
  max-width: 100%;
  padding: 0;
  overflow: hidden;
  font: inherit;
  font-size: 14px;
  font-weight: 600;
  text-align: left;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--ink);
  background: transparent;
  border: 0;
  cursor: pointer;
}

.title-link:hover {
  color: var(--brand);
}

.sku-name {
  font-size: 11px;
  color: var(--muted);
}

.unit-price,
.subtotal {
  font-family: var(--mono);
  font-size: 13px;
  color: var(--ink);
}

.subtotal {
  font-weight: 700;
  color: var(--accent);
}

.quantity-cell :deep(.el-input-number) {
  width: 112px;
}

.remove-button {
  justify-self: end;
}

.group-footer {
  padding-top: 4px;
}

.group-total {
  font-size: 13px;
  color: var(--muted);
}

.group-total strong {
  margin-left: 6px;
  font-size: 22px;
  color: var(--accent);
}

@media (max-width: 900px) {
  .cart-row {
    grid-template-columns: minmax(0, 1fr);
    gap: 10px 12px;
  }

  .unit-price,
  .quantity-cell,
  .subtotal,
  .remove-button {
    justify-self: start;
  }

  .unit-price::before {
    content: '单价 ';
    color: var(--muted);
  }

  .subtotal::before {
    content: '小计 ';
    font-family: var(--sans);
    color: var(--muted);
  }

  .remove-button {
    justify-self: end;
    margin-top: -32px;
  }
}

@media (max-width: 520px) {
  .page-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .cart-page {
    gap: 16px;
    padding-bottom: env(safe-area-inset-bottom);
  }

  .shop-group {
    padding: 14px;
  }

  .group-footer {
    align-items: flex-start;
    flex-direction: column;
  }

  .group-footer :deep(.el-button) {
    width: 100%;
  }

  .group-total strong {
    font-size: 20px;
  }
}
</style>
