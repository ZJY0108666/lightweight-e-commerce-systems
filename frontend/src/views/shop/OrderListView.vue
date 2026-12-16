<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import SafeImage from '../../components/SafeImage.vue'
import { cancelOrder, confirmOrder, fetchOrders } from '../../api/order'
import { useCartStore } from '../../stores/cart'
import type { Order, OrderStatus } from '../../types'
import {
  formatDateTime,
  formatPrice,
  orderStatusOptions,
  orderStatusTagType,
} from '../../utils/format'
import { reorderOrderItems } from '../../utils/reorder'

const router = useRouter()
const cart = useCartStore()
const reorderingOrderNo = ref<string | null>(null)

const status = ref<OrderStatus | ''>('')
const keyword = ref('')
const dateRange = ref<[string, string] | null>(null)
const orders = ref<Order[]>([])
const total = ref(0)
const page = ref(1)
const loading = ref(false)

const PAGE_SIZE = 6

onMounted(load)

watch([status, dateRange], () => {
  page.value = 1
  load()
})

async function load() {
  loading.value = true
  try {
    const result = await fetchOrders({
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

function goDetail(order: Order) {
  router.push({ name: 'shop-order-detail', params: { orderNo: order.orderNo } })
}

function canReviewOrder(order: Order): boolean {
  if (order.status !== 'COMPLETED' || !order.reviewDeadline) return false
  if (new Date(order.reviewDeadline).getTime() <= Date.now()) return false
  return order.items.some((item) => !item.reviewed)
}

function goReview(order: Order) {
  router.push({
    name: 'shop-order-detail',
    params: { orderNo: order.orderNo },
    query: { review: '1' },
  })
}

function goPay(order: Order) {
  router.push({ name: 'shop-pay', params: { orderNo: order.orderNo } })
}

async function cancel(order: Order) {
  try {
    await ElMessageBox.confirm('取消后订单不可恢复，确定取消吗？', '取消订单', {
      type: 'warning',
      confirmButtonText: '取消订单',
      cancelButtonText: '再想想',
    })
    await cancelOrder(order.orderNo)
    ElMessage.success('订单已取消')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error instanceof Error ? error.message : '取消失败')
    }
  }
}

async function confirm(order: Order) {
  try {
    await ElMessageBox.confirm('确认已经收到商品吗？', '确认收货', {
      type: 'info',
      confirmButtonText: '确认收货',
      cancelButtonText: '还没收到',
    })
    await confirmOrder(order.orderNo)
    ElMessage.success('已确认收货')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error instanceof Error ? error.message : '确认失败')
    }
  }
}

function canReorder(order: Order): boolean {
  return ['COMPLETED', 'CANCELLED', 'PENDING_RECEIPT', 'REFUNDED'].includes(order.status)
}

async function reorder(order: Order) {
  reorderingOrderNo.value = order.orderNo
  try {
    await reorderOrderItems(order, cart)
  } finally {
    reorderingOrderNo.value = null
  }
}
</script>

<template>
  <div class="orders-page">
    <header class="page-heading">
      <div>
        <p class="eyebrow">MY ORDERS</p>
        <h1>我的订单</h1>
        <p class="heading-sub">查看订单状态、支付、取消未支付订单和确认收货。</p>
      </div>
      <el-button text :loading="loading" @click="load">
        <el-icon><Refresh /></el-icon>
        刷新
      </el-button>
    </header>

    <div class="filter-toolbar">
      <el-input
        v-model="keyword"
        placeholder="搜索订单号或收货人"
        clearable
        style="width: 240px"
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

    <div class="order-list">
      <template v-if="loading && orders.length === 0">
        <div v-for="n in 3" :key="n" class="order-skeleton-card">
          <el-skeleton animated>
            <template #template>
              <div style="display: flex; justify-content: space-between; margin-bottom: 14px">
                <el-skeleton-item variant="text" style="width: 38%" />
                <el-skeleton-item variant="text" style="width: 72px" />
              </div>
              <div style="display: flex; gap: 12px; align-items: center">
                <el-skeleton-item variant="image" style="width: 56px; height: 56px; border-radius: 10px" />
                <div style="flex: 1">
                  <el-skeleton-item variant="h3" style="width: 45%" />
                  <el-skeleton-item variant="text" style="width: 65%; margin-top: 8px" />
                </div>
              </div>
            </template>
          </el-skeleton>
        </div>
      </template>

      <div v-else-if="!loading && orders.length === 0" class="empty-panel">
        <el-empty :description="status || keyword || dateRange ? '没有找到符合条件的订单' : '这里还没有订单'">
          <el-button v-if="status || keyword || dateRange" plain @click="status = ''; resetFilters()">
            查看全部订单
          </el-button>
          <el-button type="primary" plain @click="router.push('/shops')">去选购</el-button>
        </el-empty>
      </div>

      <article v-for="order in orders" :key="order.orderNo" class="order-card">
        <header class="order-head">
          <div>
            <span class="order-no">{{ order.orderNo }}</span>
            <span class="order-shop">{{ order.shopName || `店铺 #${order.shopId}` }}</span>
            <span v-if="order.fulfillmentType === 'PICKUP'" class="pickup-tag">自提</span>
            <span class="order-time">{{ formatDateTime(order.createdAt) }}</span>
          </div>
          <el-tag :type="orderStatusTagType(order.status)" effect="plain">
            {{ order.statusLabel }}
          </el-tag>
        </header>

        <div class="order-items">
          <div v-for="item in order.items" :key="`${item.skuId}-${item.spuTitle}`" class="order-item">
            <SafeImage :src="item.mainImage" :alt="item.spuTitle" />
            <div class="item-text">
              <strong>{{ item.spuTitle }}</strong>
              <span class="tabular-nums">{{ item.skuName }} · {{ formatPrice(item.priceCents) }} × {{ item.quantity }}</span>
            </div>
            <span class="item-price tabular-nums">{{ formatPrice(item.subtotalCents) }}</span>
          </div>
        </div>

        <footer class="order-foot">
          <div class="order-summary tabular-nums">
            <span>{{ order.items.reduce((sum, item) => sum + item.quantity, 0) }} 件商品</span>
            <span>合计 <strong>{{ formatPrice(order.totalCents) }}</strong></span>
          </div>
          <div class="order-actions">
            <el-button text @click="goDetail(order)">查看详情</el-button>
            <el-button
              v-if="canReorder(order)"
              plain
              :loading="reorderingOrderNo === order.orderNo"
              @click="reorder(order)"
            >
              再来一单
            </el-button>
            <el-button
              v-if="canReviewOrder(order)"
              type="primary"
              plain
              @click="goReview(order)"
            >
              评价商品
            </el-button>
            <template v-if="order.status === 'PENDING_PAYMENT'">
              <el-button text type="danger" @click="cancel(order)">取消订单</el-button>
              <el-button type="primary" @click="goPay(order)">去支付</el-button>
            </template>
            <el-button
              v-else-if="order.status === 'PENDING_RECEIPT'"
              type="primary"
              @click="confirm(order)"
            >
              确认收货
            </el-button>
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
  </div>
</template>

<style scoped>
.orders-page {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.order-skeleton-card,
.empty-panel {
  padding: 22px;
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-xs);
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
  font-family: var(--font-serif);
  font-size: clamp(30px, 4vw, 42px);
  letter-spacing: -0.02em;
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
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-xs);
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

.order-shop {
  font-size: 11px;
  color: var(--brand);
}

.order-time {
  font-size: 11px;
  color: #9a9587;
}

.pickup-tag {
  padding: 1px 6px;
  font-size: 10px;
  color: var(--brand);
  background: #eef6f2;
  border: 1px solid #cfe2dc;
  border-radius: 999px;
}

.order-items {
  display: flex;
  flex-direction: column;
}

.order-item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 13px 18px;
  border-bottom: 1px solid rgba(227, 222, 209, 0.55);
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

.order-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  padding: 14px 18px;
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
  gap: 6px;
}

.pagination {
  display: flex;
  justify-content: center;
  padding-top: 8px;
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

  .filter-toolbar {
    width: 100%;
  }

  .filter-toolbar :deep(.el-input),
  .filter-toolbar :deep(.el-date-editor) {
    width: 100% !important;
  }

  .status-tabs {
    flex-wrap: nowrap;
    overflow-x: auto;
    padding-bottom: 10px;
    scrollbar-width: none;
  }

  .status-tabs::-webkit-scrollbar {
    display: none;
  }

  .status-chip {
    flex: 0 0 auto;
  }
}
</style>
