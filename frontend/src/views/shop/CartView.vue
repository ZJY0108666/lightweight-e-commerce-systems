<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, ShoppingCart } from '@element-plus/icons-vue'
import { fetchCart, removeCart, updateCart } from '../../api/cart'
import { useCartStore } from '../../stores/cart'
import type { CartItem } from '../../types'
import { formatPrice } from '../../utils/format'

const router = useRouter()
const cartStore = useCartStore()

const items = ref<CartItem[]>([])
const selectedIds = ref<number[]>([])
const loading = ref(false)

function selectable(item: CartItem): boolean {
  return item.valid && item.stock > 0 && item.stock >= item.quantity
}

const allSelected = computed(() => {
  const ids = items.value.filter(selectable).map((item) => item.id)
  return ids.length > 0 && ids.every((id) => selectedIds.value.includes(id))
})

const selectedItems = computed(() =>
  items.value.filter((item) => selectedIds.value.includes(item.id)),
)

const selectedCount = computed(() =>
  selectedItems.value.reduce((sum, item) => sum + item.quantity, 0),
)

const totalCents = computed(() =>
  selectedItems.value.reduce((sum, item) => sum + item.priceCents * item.quantity, 0),
)

onMounted(load)

async function load() {
  loading.value = true
  try {
    items.value = await fetchCart()
    selectedIds.value = items.value.filter(selectable).map((item) => item.id)
    await cartStore.refresh()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '购物车加载失败')
  } finally {
    loading.value = false
  }
}

function toggleAll() {
  const selectableIds = items.value.filter(selectable).map((item) => item.id)
  selectedIds.value = allSelected.value ? [] : selectableIds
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

function checkout() {
  if (selectedItems.value.length === 0) {
    ElMessage.warning('请选择要结算的商品')
    return
  }
  const invalid = selectedItems.value.find((item) => !selectable(item))
  if (invalid) {
    ElMessage.warning('存在失效或库存不足的商品，请先调整数量')
    return
  }
  router.push({
    name: 'shop-checkout',
    query: { ids: selectedItems.value.map((item) => item.id).join(',') },
  })
}
</script>

<template>
  <div class="cart-page" v-loading="loading">
    <header class="page-heading">
      <div>
        <p class="eyebrow">YOUR CART</p>
        <h1>购物车</h1>
        <p class="heading-sub">购物车不锁定价格和库存，结算时会再次校验。</p>
      </div>
      <el-button text @click="router.push('/shop/products')">继续挑选</el-button>
    </header>

    <el-empty v-if="!loading && items.length === 0" description="购物车还是空的">
      <el-button type="primary" @click="router.push('/shop/products')">
        <el-icon><ShoppingCart /></el-icon>
        去逛逛
      </el-button>
    </el-empty>

    <template v-else>
      <div class="list-head">
        <el-checkbox :model-value="allSelected" @change="toggleAll">全选</el-checkbox>
        <span>商品信息</span>
        <span>单价</span>
        <span>数量</span>
        <span>小计</span>
        <span>操作</span>
      </div>

      <el-checkbox-group v-model="selectedIds" class="cart-list">
        <div v-for="item in items" :key="item.id" class="cart-row" :class="{ invalid: !selectable(item) }">
          <el-checkbox :value="item.id" :disabled="!selectable(item)" class="row-check" />

          <div class="product-cell">
            <img :src="item.mainImage" :alt="item.spuTitle" />
            <div class="product-text">
              <button type="button" class="title-link" @click="router.push(`/shop/products/${item.spuId}`)">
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
      </el-checkbox-group>

      <div class="summary-bar">
        <div class="summary-info">
          <span>已选 <strong>{{ selectedCount }}</strong> 件</span>
          <span class="summary-total">合计 <strong>{{ formatPrice(totalCents) }}</strong></span>
        </div>
        <div class="summary-actions">
          <span class="summary-note">支付后由商家发货</span>
          <el-button type="primary" size="large" :disabled="selectedItems.length === 0" @click="checkout">
            去结算
          </el-button>
        </div>
      </div>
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

.list-head,
.cart-row {
  display: grid;
  grid-template-columns: 42px minmax(0, 1fr) 96px 132px 96px 42px;
  align-items: center;
  gap: 14px;
}

.list-head {
  padding: 10px 16px;
  font-size: 11px;
  letter-spacing: 0.06em;
  color: var(--muted);
  border-bottom: 1px solid var(--line);
}

.cart-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.cart-row {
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

.row-check {
  justify-self: start;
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

.quantity-cell {
  justify-self: start;
}

.quantity-cell :deep(.el-input-number) {
  width: 112px;
}

.remove-button {
  justify-self: end;
}

.summary-bar {
  position: sticky;
  bottom: 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  margin-top: 6px;
  padding: 16px 20px;
  background: rgba(251, 250, 246, 0.94);
  border: 1px solid var(--line);
  border-radius: 16px;
  box-shadow: 0 16px 36px rgba(31, 55, 47, 0.1);
  backdrop-filter: blur(12px);
}

.summary-info {
  display: flex;
  align-items: baseline;
  gap: 18px;
  font-size: 13px;
  color: var(--muted);
}

.summary-info strong {
  color: var(--ink);
}

.summary-total strong {
  font-size: 22px;
  color: var(--accent);
}

.summary-actions {
  display: flex;
  align-items: center;
  gap: 16px;
}

.summary-note {
  font-size: 11px;
  color: #9a9587;
}

@media (max-width: 900px) {
  .list-head {
    display: none;
  }

  .cart-row {
    grid-template-columns: 30px minmax(0, 1fr);
    gap: 10px 12px;
  }

  .unit-price,
  .quantity-cell,
  .subtotal,
  .remove-button {
    grid-column: 2;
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

  .summary-bar {
    flex-direction: column;
    align-items: flex-start;
  }

  .summary-actions {
    width: 100%;
    justify-content: space-between;
  }
}

@media (max-width: 520px) {
  .page-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .summary-actions {
    flex-direction: column;
    align-items: stretch;
  }

  .summary-actions :deep(.el-button) {
    width: 100%;
  }

  .cart-page {
    gap: 16px;
    padding-bottom: env(safe-area-inset-bottom);
  }

  .summary-bar {
    bottom: calc(8px + env(safe-area-inset-bottom));
    padding: 12px 14px;
    border-radius: 14px;
  }

  .summary-info {
    gap: 10px;
    font-size: 12px;
  }

  .summary-total strong {
    font-size: 20px;
  }
}
</style>
