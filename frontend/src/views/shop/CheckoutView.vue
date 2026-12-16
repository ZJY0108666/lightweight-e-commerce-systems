<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Location, Plus } from '@element-plus/icons-vue'
import AddressDialog from '../../components/AddressDialog.vue'
import { fetchAddresses } from '../../api/address'
import { fetchCart } from '../../api/cart'
import { fetchDailyMenu } from '../../api/menu'
import { createOrder } from '../../api/order'
import { fetchShopPickupSlots } from '../../api/pickup'
import { useCartStore } from '../../stores/cart'
import type { Address, CartItem, DailyMenu, FulfillmentType, PickupSlotInfo } from '../../types'
import { formatPrice } from '../../utils/format'

const route = useRoute()
const router = useRouter()
const cartStore = useCartStore()

const items = ref<CartItem[]>([])
const addresses = ref<Address[]>([])
const selectedAddressId = ref<number | null>(null)
const loading = ref(false)
const submitting = ref(false)
const addressDialogVisible = ref(false)
const clientRequestId = ref(createRequestId())

function createRequestId(): string {
  const uuid = globalThis.crypto?.randomUUID?.()
  return uuid ?? `order-${Date.now()}-${Math.random().toString(16).slice(2)}`
}

const idsFromQuery = computed(() => {
  const raw = route.query.ids
  if (typeof raw !== 'string') return null
  const ids = raw
    .split(',')
    .map((part) => Number(part))
    .filter((value) => Number.isFinite(value))
  return ids.length > 0 ? ids : null
})

const buyNowSkuId = computed(() => {
  const raw = route.query.buyNowSkuId
  const value = typeof raw === 'string' ? Number(raw) : NaN
  return Number.isFinite(value) ? value : null
})

const buyNowQuantity = computed(() => {
  const raw = route.query.buyNowQuantity
  const value = typeof raw === 'string' ? Number(raw) : NaN
  return Number.isFinite(value) && value > 0 ? Math.min(99, Math.floor(value)) : null
})

const selectedItems = computed(() => {
  const ids = idsFromQuery.value
  const list = ids ? items.value.filter((item) => ids.includes(item.id)) : items.value
  const buyNowQty = buyNowQuantity.value
  if (buyNowSkuId.value === null || buyNowQty === null || list.length !== 1) {
    return list
  }
  return list.map((item) =>
    item.skuId === buyNowSkuId.value
      ? { ...item, quantity: Math.min(buyNowQty, Math.max(1, item.stock)) }
      : item,
  )
})

const missingSelectedIds = computed(() => {
  const ids = idsFromQuery.value
  if (!ids) return []
  const present = new Set(items.value.map((item) => item.id))
  return ids.filter((id) => !present.has(id))
})

const tooManyItems = computed(() => selectedItems.value.length > 20)

const totalCents = computed(() =>
  selectedItems.value.reduce((sum, item) => sum + item.priceCents * item.quantity, 0),
)

const hasInvalidItem = computed(() =>
  selectedItems.value.some((item) => !item.valid || item.stock < item.quantity || item.stock <= 0),
)

const selectedAddress = computed(() =>
  addresses.value.find((address) => address.id === selectedAddressId.value),
)

const mixedShop = computed(
  () => new Set(selectedItems.value.map((item) => item.shopId)).size > 1,
)
const selectedShopName = computed(() => selectedItems.value[0]?.shopName ?? '')
const selectedShopId = computed(() => selectedItems.value[0]?.shopId ?? null)

const dailyMenu = ref<DailyMenu | null>(null)
const pickupSlots = ref<PickupSlotInfo[]>([])
const fulfillment = ref<FulfillmentType>('DELIVERY')
const selectedPickupSlot = ref('')
const pickupLoading = ref(false)

const pickupEligible = computed(() => {
  if (!dailyMenu.value?.published || dailyMenu.value.items.length === 0) return false
  if (selectedItems.value.length === 0 || mixedShop.value) return false
  const menuSpuIds = new Set(dailyMenu.value.items.map((item) => item.spuId))
  return selectedItems.value.every((item) => menuSpuIds.has(item.spuId))
})
const availablePickupSlots = computed(() =>
  pickupSlots.value.filter((slot) => slot.remaining > 0),
)
const menuOrderBlocked = computed(() => pickupEligible.value && dailyMenu.value?.cutoffPassed === true)

const canSubmit = computed(
  () =>
    selectedItems.value.length > 0 &&
    selectedAddressId.value !== null &&
    !hasInvalidItem.value &&
    !mixedShop.value &&
    missingSelectedIds.value.length === 0 &&
    !tooManyItems.value &&
    !menuOrderBlocked.value &&
    (fulfillment.value !== 'PICKUP' || selectedPickupSlot.value !== ''),
)

async function loadPickupOptions() {
  const shopId = selectedShopId.value
  if (!shopId || mixedShop.value) {
    dailyMenu.value = null
    pickupSlots.value = []
    fulfillment.value = 'DELIVERY'
    selectedPickupSlot.value = ''
    return
  }
  pickupLoading.value = true
  try {
    const [menu, slots] = await Promise.all([
      fetchDailyMenu(shopId).catch(() => null),
      fetchShopPickupSlots(shopId).catch(() => [] as PickupSlotInfo[]),
    ])
    dailyMenu.value = menu
    pickupSlots.value = slots
    if (pickupEligible.value && slots.some((slot) => slot.remaining > 0)) {
      fulfillment.value = 'PICKUP'
      selectedPickupSlot.value = slots.find((slot) => slot.remaining > 0)?.slot ?? ''
    } else {
      fulfillment.value = 'DELIVERY'
      selectedPickupSlot.value = ''
    }
  } finally {
    pickupLoading.value = false
  }
}

onMounted(load)

async function load() {
  loading.value = true
  try {
    const [cartItems, addressList] = await Promise.all([fetchCart(), fetchAddresses()])
    items.value = cartItems
    addresses.value = addressList
    const preferred = addressList.find((address) => address.isDefault) ?? addressList[0]
    selectedAddressId.value = preferred?.id ?? null
    await loadPickupOptions()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '结算信息加载失败')
  } finally {
    loading.value = false
  }
}

async function reloadAddresses() {
  try {
    addresses.value = await fetchAddresses()
    if (!addresses.value.some((address) => address.id === selectedAddressId.value)) {
      const preferred = addresses.value.find((address) => address.isDefault) ?? addresses.value[0]
      selectedAddressId.value = preferred?.id ?? null
    }
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '地址刷新失败')
  }
}

async function submit() {
  if (submitting.value) return
  if (!selectedAddressId.value) {
    ElMessage.warning('请选择收货地址')
    return
  }
  if (selectedItems.value.length === 0) {
    ElMessage.warning('没有可结算的商品')
    return
  }
  if (hasInvalidItem.value) {
    ElMessage.warning('存在失效或库存不足的商品，请回购物车调整')
    return
  }
  if (mixedShop.value) {
    ElMessage.warning('一笔订单只能结算同一家店铺的商品')
    return
  }
  if (missingSelectedIds.value.length > 0) {
    ElMessage.warning('部分商品已不在购物车中，请回到购物车重新选择')
    return
  }
  if (tooManyItems.value) {
    ElMessage.warning('单笔订单最多 20 个商品规格')
    return
  }
  if (menuOrderBlocked.value) {
    ElMessage.warning('今日菜单已截单，请明天再来')
    return
  }
  if (fulfillment.value === 'PICKUP' && !selectedPickupSlot.value) {
    ElMessage.warning('请选择自提时段')
    return
  }

  submitting.value = true
  try {
    const order = await createOrder({
      addressId: selectedAddressId.value,
      fulfillmentType: fulfillment.value,
      pickupSlot: fulfillment.value === 'PICKUP' ? selectedPickupSlot.value : undefined,
      items: selectedItems.value.map((item) => ({
        skuId: item.skuId,
        quantity: item.quantity,
      })),
      clientRequestId: clientRequestId.value,
    })
    await cartStore.refresh()
    await router.replace({ name: 'shop-pay', params: { orderNo: order.orderNo } })
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '订单提交失败')
    await load()
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="checkout-page" v-loading="loading">
    <header class="page-heading">
      <div>
        <p class="eyebrow">CHECKOUT</p>
        <h1>确认订单</h1>
        <p class="heading-sub">核对收货信息和商品快照，提交后在支付页完成支付。</p>
      </div>
      <el-button text @click="router.back()">返回</el-button>
    </header>

    <el-empty v-if="!loading && selectedItems.length === 0" description="没有可结算的商品">
      <el-button type="primary" @click="router.push('/shop/cart')">回到购物车</el-button>
    </el-empty>

    <template v-else>
      <section class="panel">
        <div class="panel-heading">
          <div>
            <p class="eyebrow">{{ fulfillment === 'PICKUP' ? 'CONTACT' : 'DELIVERY' }}</p>
            <h2>
              <el-icon><Location /></el-icon>
              {{ fulfillment === 'PICKUP' ? '联系信息' : '收货地址' }}
            </h2>
          </div>
          <el-button text type="primary" @click="addressDialogVisible = true">
            <el-icon><Plus /></el-icon>
            新增地址
          </el-button>
        </div>
        <p v-if="fulfillment === 'PICKUP'" class="pickup-contact-note">
          自提订单不需要配送地址，这里的联系人和手机号仅用于取餐联系。
        </p>

        <div v-if="addresses.length === 0" class="empty-address">
          还没有收货地址，请先新增一个。
        </div>

        <div v-else class="address-grid">
          <button
            v-for="address in addresses"
            :key="address.id"
            type="button"
            class="address-card"
            :class="{ active: selectedAddressId === address.id }"
            @click="selectedAddressId = address.id"
          >
            <div class="address-top">
              <strong>{{ address.receiver }}</strong>
              <span>{{ address.phone }}</span>
              <el-tag v-if="address.isDefault" size="small" effect="plain">默认</el-tag>
            </div>
            <p>{{ address.addressLine }}</p>
            <span v-if="selectedAddressId === address.id" class="selected-mark">已选择</span>
          </button>
        </div>
      </section>

      <section v-if="pickupEligible" class="panel fulfillment-panel" v-loading="pickupLoading">
        <div class="panel-heading">
          <div>
            <p class="eyebrow">FULFILLMENT</p>
            <h2>取餐方式</h2>
          </div>
          <el-tag v-if="fulfillment === 'PICKUP'" type="success" effect="plain">
            今日菜单自提
          </el-tag>
        </div>
        <el-radio-group v-model="fulfillment">
          <el-radio-button value="PICKUP">到店自提</el-radio-button>
          <el-radio-button value="DELIVERY">配送</el-radio-button>
        </el-radio-group>
        <div v-if="fulfillment === 'PICKUP'" class="pickup-options">
          <p>选择自提时段；到店把订单里的 6 位取餐码出示给店员。</p>
          <div class="pickup-slot-grid">
            <button
              v-for="slot in pickupSlots"
              :key="slot.slot"
              type="button"
              class="pickup-slot-card"
              :class="{ active: selectedPickupSlot === slot.slot }"
              :disabled="slot.remaining <= 0"
              @click="selectedPickupSlot = slot.slot"
            >
              <strong>{{ slot.slot }}</strong>
              <span>{{ slot.remaining > 0 ? `剩余 ${slot.remaining} 份` : '已满' }}</span>
            </button>
          </div>
          <p v-if="availablePickupSlots.length === 0" class="pickup-full">
            今天自提时段已满，请选择配送或明天再来。
          </p>
        </div>
      </section>

      <section class="panel">
        <div class="panel-heading">
          <div>
            <p class="eyebrow">ITEMS</p>
            <h2>商品清单</h2>
          </div>
          <span class="item-count">
            {{ selectedShopName }} · 共 {{ selectedItems.length }} 项
          </span>
        </div>

        <div class="item-list">
          <div v-for="item in selectedItems" :key="item.id" class="item-row">
            <img :src="item.mainImage" :alt="item.spuTitle" />
            <div class="item-main">
              <strong>{{ item.spuTitle }}</strong>
              <span>{{ item.skuName }} · {{ formatPrice(item.priceCents) }} × {{ item.quantity }}</span>
              <el-tag v-if="!item.valid" size="small" type="info" effect="plain">已失效</el-tag>
              <el-tag
                v-else-if="item.stock < item.quantity"
                size="small"
                type="warning"
                effect="plain"
              >
                库存不足
              </el-tag>
            </div>
            <span class="item-subtotal">{{ formatPrice(item.priceCents * item.quantity) }}</span>
          </div>
        </div>
      </section>

      <el-alert
        v-if="mixedShop"
        type="error"
        :closable="false"
        show-icon
        title="所选商品来自多家店铺，请回到购物车按店铺分别结算。"
      />
      <el-alert
        v-if="missingSelectedIds.length > 0"
        type="error"
        :closable="false"
        show-icon
        title="部分商品已不在购物车中，请回到购物车重新选择。"
      />
      <el-alert
        v-if="tooManyItems"
        type="warning"
        :closable="false"
        show-icon
        title="单笔订单最多 20 个商品规格，请分批结算。"
      />
      <el-alert
        v-if="hasInvalidItem"
        type="warning"
        :closable="false"
        show-icon
        title="部分商品已失效或库存不足，请回到购物车调整后再结算。"
      />
      <el-alert
        v-if="menuOrderBlocked"
        type="warning"
        :closable="false"
        show-icon
        title="今日菜单已截单，无法再下这份菜单；请明天再来或先看看其他商品。"
      />

      <section class="submit-bar">
        <div class="submit-address">
          <span>{{ fulfillment === 'PICKUP' ? '自提' : '送至' }}</span>
          <strong>
            {{
              fulfillment === 'PICKUP'
                ? `${selectedShopName} · ${selectedPickupSlot || '请选择自提时段'}`
                : (selectedAddress ? selectedAddress.addressLine : '请选择收货地址')
            }}
          </strong>
        </div>
        <div class="submit-total">
          <span>应付金额</span>
          <strong>{{ formatPrice(totalCents) }}</strong>
        </div>
        <el-button type="primary" size="large" :loading="submitting" :disabled="!canSubmit" @click="submit">
          提交订单并去支付
        </el-button>
      </section>
    </template>

    <AddressDialog
      v-model="addressDialogVisible"
      :address="null"
      @saved="reloadAddresses"
    />
  </div>
</template>

<style scoped>
.checkout-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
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

.panel {
  padding: 24px;
  background: rgba(255, 255, 255, 0.68);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.pickup-contact-note {
  margin: -6px 0 14px;
  font-size: 12px;
  color: var(--muted);
}

.pickup-options {
  display: grid;
  gap: 10px;
  margin-top: 14px;
}

.pickup-options > p {
  margin: 0;
  font-size: 12px;
  color: var(--muted);
}

.pickup-slot-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.pickup-slot-card {
  display: grid;
  gap: 3px;
  padding: 12px 14px;
  font: inherit;
  text-align: left;
  background: #fbf9f2;
  border: 1px solid var(--line);
  border-radius: 12px;
  cursor: pointer;
  transition: border-color 0.18s ease, background 0.18s ease, transform 0.18s ease;
}

.pickup-slot-card strong {
  font-family: var(--mono);
  font-size: 13px;
}

.pickup-slot-card span {
  font-size: 11px;
  color: var(--muted);
}

.pickup-slot-card:hover:not(:disabled) {
  transform: translateY(-1px);
}

.pickup-slot-card.active {
  background: #eef6f2;
  border-color: var(--brand);
  box-shadow: 0 0 0 1px var(--brand) inset;
}

.pickup-slot-card:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.pickup-full {
  color: #a44934 !important;
}

@media (max-width: 560px) {
  .pickup-slot-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

.panel-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;
}

.panel-heading h2 {
  display: flex;
  align-items: center;
  gap: 7px;
  margin: 0;
  font-size: 20px;
}

.item-count {
  font-size: 12px;
  color: var(--muted);
}

.empty-address {
  padding: 22px;
  font-size: 13px;
  text-align: center;
  color: var(--muted);
  border: 1px dashed var(--line);
  border-radius: 12px;
}

.address-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.address-card {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 16px;
  font: inherit;
  text-align: left;
  color: var(--ink);
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 12px;
  cursor: pointer;
  transition: all 0.18s ease;
}

.address-card:hover,
.address-card.active {
  background: #eef6f2;
  border-color: var(--brand);
}

.address-top {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 13px;
}

.address-top span {
  font-size: 12px;
  color: var(--muted);
}

.address-card p {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--muted);
}

.selected-mark {
  position: absolute;
  right: 12px;
  bottom: 10px;
  font-size: 10px;
  color: var(--brand);
}

.item-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.item-row {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 10px 0;
  border-bottom: 1px solid rgba(227, 222, 209, 0.65);
}

.item-row:last-child {
  border-bottom: 0;
}

.item-row img {
  width: 68px;
  height: 54px;
  object-fit: cover;
  border-radius: 9px;
  background: #e8e1d3;
}

.item-main {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 4px;
  flex: 1;
  min-width: 0;
}

.item-main strong {
  font-size: 13px;
}

.item-main span {
  font-size: 11px;
  color: var(--muted);
}

.item-subtotal {
  font-family: var(--mono);
  font-size: 13px;
  font-weight: 700;
  color: var(--accent);
}

.submit-bar {
  position: sticky;
  bottom: 16px;
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 16px 20px;
  background: rgba(251, 250, 246, 0.95);
  border: 1px solid var(--line);
  border-radius: 16px;
  box-shadow: 0 16px 36px rgba(31, 55, 47, 0.1);
  backdrop-filter: blur(12px);
}

.submit-address {
  display: flex;
  flex-direction: column;
  gap: 4px;
  flex: 1;
  min-width: 0;
  font-size: 11px;
  color: var(--muted);
}

.submit-address strong {
  overflow: hidden;
  font-size: 12px;
  font-weight: 500;
  color: var(--ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.submit-total {
  display: flex;
  align-items: baseline;
  gap: 8px;
  font-size: 12px;
  color: var(--muted);
}

.submit-total strong {
  font-size: 24px;
  color: var(--accent);
}

@media (max-width: 760px) {
  .address-grid {
    grid-template-columns: 1fr;
  }

  .submit-bar {
    bottom: calc(8px + env(safe-area-inset-bottom));
    flex-direction: column;
    align-items: stretch;
    padding: 12px 14px;
    border-radius: 14px;
  }

  .submit-total {
    justify-content: space-between;
  }

  .checkout-page {
    padding-bottom: env(safe-area-inset-bottom);
  }
}

@media (max-width: 520px) {
  .page-heading {
    align-items: flex-start;
    flex-direction: column;
  }
}
</style>
