<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Refresh, Search, Van } from '@element-plus/icons-vue'
import QuickPickupBar from '../../components/QuickPickupBar.vue'
import { fetchMerchantOrders, shipOrder } from '../../api/merchant'
import type { Order, OrderStatus } from '../../types'
import {
  formatDateTime,
  formatPrice,
  orderStatusOptions,
  orderStatusTagType,
} from '../../utils/format'

const status = ref<OrderStatus | ''>('')
const keyword = ref('')
const dateRange = ref<[string, string] | null>(null)
const orders = ref<Order[]>([])
const total = ref(0)
const page = ref(1)
const loading = ref(false)

const shipDialogVisible = ref(false)
const shippingOrder = ref<Order | null>(null)
const shipping = ref(false)
const shipForm = reactive({ logisticsCompany: '顺丰速运', logisticsNo: '' })

const PAGE_SIZE = 10

onMounted(load)

watch([status, dateRange], () => {
  page.value = 1
  load()
})

async function load() {
  loading.value = true
  try {
    const result = await fetchMerchantOrders({
      status: status.value,
      keyword: keyword.value.trim(),
      from: dateRange.value?.[0],
      to: dateRange.value?.[1],
      page: page.value,
      size: PAGE_SIZE,
    })
    orders.value = result.items
    total.value = result.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '订单加载失败')
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

function resetFilters() {
  keyword.value = ''
  dateRange.value = null
  page.value = 1
  load()
}

function changePage(nextPage: number) {
  page.value = nextPage
  load()
}

function openShip(order: Order) {
  shippingOrder.value = order
  shipForm.logisticsCompany = '顺丰速运'
  shipForm.logisticsNo = ''
  shipDialogVisible.value = true
}

async function submitShip() {
  if (!shippingOrder.value) return
  if (!shipForm.logisticsCompany.trim() || !shipForm.logisticsNo.trim()) {
    ElMessage.warning('请填写物流公司和物流单号')
    return
  }
  shipping.value = true
  try {
    await shipOrder(shippingOrder.value.orderNo, {
      logisticsCompany: shipForm.logisticsCompany.trim(),
      logisticsNo: shipForm.logisticsNo.trim(),
    })
    ElMessage.success('发货成功')
    shipDialogVisible.value = false
    window.dispatchEvent(new CustomEvent('merchant:orders-changed'))
    await load()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '发货失败')
  } finally {
    shipping.value = false
  }
}
</script>

<template>
  <div class="merchant-orders">
    <header class="page-heading">
      <div>
        <p class="eyebrow">STORE ORDERS</p>
        <h1>本店订单</h1>
        <p class="heading-sub">
          只能查看和操作本店订单；配送订单填写物流公司和单号，自提订单到取餐台核销。
        </p>
      </div>
      <el-button text :loading="loading" @click="load">
        <el-icon><Refresh /></el-icon>
        刷新
      </el-button>
    </header>

    <QuickPickupBar @checked-in="load" />

    <div class="filter-toolbar">
      <el-input
        v-model="keyword"
        placeholder="搜索订单号、收货人或手机号"
        clearable
        style="width: 260px"
        @keyup.enter="search"
        @clear="search"
      >
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
      <el-date-picker
        v-model="dateRange"
        type="daterange"
        value-format="YYYY-MM-DD"
        range-separator="至"
        start-placeholder="下单开始"
        end-placeholder="下单结束"
        style="width: 250px"
      />
      <el-button plain @click="search">查询</el-button>
      <el-button text @click="resetFilters">重置</el-button>
    </div>

    <div class="status-tabs">
      <button
        v-for="option in orderStatusOptions"
        :key="option.value"
        type="button"
        class="status-chip"
        :class="{ active: status === option.value }"
        @click="status = option.value"
      >
        {{ option.label }}
      </button>
    </div>

    <div v-loading="loading" class="order-list">
      <el-empty v-if="!loading && orders.length === 0" description="暂无订单" />

      <article v-for="order in orders" :key="order.orderNo" class="order-card">
        <header class="order-head">
          <div>
            <span class="order-no">{{ order.orderNo }}</span>
            <span class="order-time">{{ formatDateTime(order.createdAt) }}</span>
          </div>
          <el-tag :type="orderStatusTagType(order.status)" effect="plain">
            {{ order.statusLabel }}
          </el-tag>
        </header>

        <div class="order-body">
          <div class="buyer-info">
            <span class="buyer-name">{{ order.receiver }}</span>
            <span>{{ order.phone }}</span>
            <span v-if="order.fulfillmentType === 'PICKUP'" class="buyer-address">
              自提 · {{ order.pickupSlot }} · 取餐码 {{ order.pickupCode }}
            </span>
            <span v-else class="buyer-address">{{ order.addressLine }}</span>
          </div>

          <div class="order-items">
            <div v-for="item in order.items" :key="`${item.skuId}-${item.spuTitle}`" class="order-item">
              <img :src="item.mainImage" :alt="item.spuTitle" />
              <div class="item-text">
                <strong>{{ item.spuTitle }}</strong>
                <span>{{ item.skuName }} · {{ formatPrice(item.priceCents) }} × {{ item.quantity }}</span>
              </div>
              <span class="item-price">{{ formatPrice(item.subtotalCents) }}</span>
            </div>
          </div>

          <div
            v-if="order.fulfillmentType !== 'PICKUP' && order.logisticsCompany"
            class="logistics-info"
          >
            <el-icon><Van /></el-icon>
            {{ order.logisticsCompany }} · {{ order.logisticsNo }}
            <span>发货时间 {{ formatDateTime(order.shippedAt) }}</span>
          </div>
        </div>

        <footer class="order-foot">
          <div class="order-summary">
            <span>{{ order.items.reduce((sum, item) => sum + item.quantity, 0) }} 件商品</span>
            <span>合计 <strong>{{ formatPrice(order.totalCents) }}</strong></span>
          </div>
          <div class="order-actions">
            <el-button
              v-if="order.status === 'PENDING_SHIPMENT' && order.fulfillmentType !== 'PICKUP'"
              type="primary"
              @click="openShip(order)"
            >
              发货
            </el-button>
            <RouterLink
              v-else-if="order.status === 'PENDING_SHIPMENT' && order.fulfillmentType === 'PICKUP'"
              to="/merchant/pickups"
              class="pickup-link"
            >
              自提 · 去取餐台核销
            </RouterLink>
            <span v-else-if="order.status === 'PENDING_RECEIPT'" class="action-note">
              等待消费者确认收货
            </span>
            <span v-else-if="order.status === 'COMPLETED'" class="action-note">订单已完成</span>
            <span v-else-if="order.status === 'PENDING_PAYMENT'" class="action-note">
              等待消费者支付
            </span>
          </div>
        </footer>
      </article>
    </div>

    <div v-if="total > PAGE_SIZE" class="pagination">
      <el-pagination
        background
        layout="prev, pager, next"
        :page-size="PAGE_SIZE"
        :total="total"
        :current-page="page"
        @current-change="changePage"
      />
    </div>

    <el-dialog v-model="shipDialogVisible" title="订单发货" width="460px" destroy-on-close>
      <div v-if="shippingOrder" class="ship-summary">
        <span>订单号</span>
        <strong>{{ shippingOrder.orderNo }}</strong>
        <span>收货人</span>
        <strong>{{ shippingOrder.receiver }} · {{ shippingOrder.phone }}</strong>
        <span>地址</span>
        <strong>{{ shippingOrder.addressLine }}</strong>
      </div>
      <el-form label-position="top" class="ship-form">
        <el-form-item label="物流公司">
          <el-input v-model="shipForm.logisticsCompany" maxlength="50" placeholder="例如：顺丰速运" />
        </el-form-item>
        <el-form-item label="物流单号">
          <el-input v-model="shipForm.logisticsNo" maxlength="50" placeholder="请输入物流单号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="shipDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="shipping" @click="submitShip">确认发货</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.merchant-orders {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.page-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
}

.page-heading h1 {
  margin: 0;
  font-size: clamp(30px, 4vw, 44px);
  letter-spacing: -0.03em;
}

.eyebrow {
  margin: 0 0 9px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.heading-sub {
  margin: 12px 0 0;
  font-size: 13px;
  color: var(--muted);
}

.filter-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.status-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding: 14px 0;
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}

.status-chip {
  padding: 8px 14px;
  font: inherit;
  font-size: 12px;
  color: var(--muted);
  background: transparent;
  border: 1px solid var(--line);
  border-radius: 999px;
  cursor: pointer;
}

.status-chip:hover,
.status-chip.active {
  color: #f6f1e6;
  background: var(--brand);
  border-color: var(--brand);
}

.order-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-height: 200px;
}

.order-card {
  overflow: hidden;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--line);
  border-radius: 16px;
}

.order-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 13px 18px;
  background: rgba(246, 243, 234, 0.6);
  border-bottom: 1px solid var(--line);
}

.order-head div {
  display: flex;
  align-items: baseline;
  gap: 14px;
}

.order-no {
  font-family: var(--mono);
  font-size: 12px;
  color: var(--ink);
}

.order-time {
  font-size: 11px;
  color: #9a9587;
}

.order-body {
  padding: 0 18px;
}

.buyer-info {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 14px;
  padding: 13px 0;
  font-size: 11px;
  color: var(--muted);
  border-bottom: 1px solid rgba(227, 222, 209, 0.55);
}

.buyer-name {
  font-weight: 600;
  color: var(--ink);
}

.buyer-address {
  flex-basis: 100%;
}

.order-items {
  display: flex;
  flex-direction: column;
}

.order-item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 12px 0;
  border-bottom: 1px solid rgba(227, 222, 209, 0.5);
}

.order-item:last-child {
  border-bottom: 0;
}

.order-item img {
  width: 62px;
  height: 50px;
  object-fit: cover;
  border-radius: 8px;
  background: #e8e1d3;
}

.item-text {
  display: flex;
  flex-direction: column;
  gap: 4px;
  flex: 1;
  min-width: 0;
}

.item-text strong {
  font-size: 13px;
}

.item-text span {
  font-size: 11px;
  color: var(--muted);
}

.item-price {
  font-family: var(--mono);
  font-size: 12px;
  color: var(--ink);
}

.logistics-info {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 10px 0;
  font-size: 11px;
  color: var(--brand);
  border-top: 1px solid rgba(227, 222, 209, 0.55);
}

.logistics-info span {
  margin-left: auto;
  color: #9a9587;
}

.order-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  padding: 13px 18px;
  background: rgba(251, 250, 246, 0.6);
  border-top: 1px solid var(--line);
}

.order-summary {
  display: flex;
  align-items: baseline;
  gap: 14px;
  font-size: 12px;
  color: var(--muted);
}

.order-summary strong {
  font-size: 20px;
  color: var(--accent);
}

.order-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.action-note {
  font-size: 11px;
  color: #9a9587;
}

.pickup-link {
  display: inline-flex;
  align-items: center;
  padding: 7px 12px;
  font-size: 12px;
  font-weight: 600;
  color: var(--brand);
  background: #eef6f2;
  border: 1px solid #cfe2dc;
  border-radius: 8px;
}

.pickup-link:hover {
  background: #e0efe8;
}

.pagination {
  display: flex;
  justify-content: center;
  padding-top: 8px;
}

.ship-summary {
  display: grid;
  grid-template-columns: auto 1fr;
  gap: 7px 14px;
  margin-bottom: 20px;
  padding: 14px;
  font-size: 11px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 10px;
}

.ship-summary span {
  color: var(--muted);
}

.ship-summary strong {
  font-weight: 500;
  color: var(--ink);
}

.ship-form :deep(.el-form-item) {
  margin-bottom: 16px;
}

@media (max-width: 640px) {
  .page-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .order-head div {
    flex-direction: column;
    gap: 4px;
  }

  .order-foot {
    align-items: flex-start;
    flex-direction: column;
  }

  .order-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
