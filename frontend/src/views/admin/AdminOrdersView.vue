<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import { fetchAdminAfterSales, fetchAdminOrders } from '../../api/admin'
import type { AfterSale, AfterSaleStatus, Order, OrderStatus } from '../../types'
import {
  afterSaleStatusOptions,
  afterSaleStatusTagType,
  formatDateTime,
  formatPrice,
  orderStatusTagType,
} from '../../utils/format'

type TabKey = 'orders' | 'afterSales'

const activeTab = ref<TabKey>('orders')

const orderStatus = ref<OrderStatus | ''>('')
const orderKeyword = ref('')
const orderPage = ref(1)
const orderTotal = ref(0)
const orders = ref<Order[]>([])
const ordersLoading = ref(false)
const orderDetailVisible = ref(false)
const currentOrder = ref<Order | null>(null)
const ORDER_PAGE_SIZE = 10

const saleStatus = ref<AfterSaleStatus | ''>('')
const saleKeyword = ref('')
const salePage = ref(1)
const saleTotal = ref(0)
const afterSales = ref<AfterSale[]>([])
const salesLoading = ref(false)
const saleDetailVisible = ref(false)
const currentSale = ref<AfterSale | null>(null)
const SALE_PAGE_SIZE = 10

const orderStatusOptions: Array<{ value: OrderStatus | ''; label: string }> = [
  { value: '', label: '全部' },
  { value: 'PENDING_PAYMENT', label: '待支付' },
  { value: 'PENDING_SHIPMENT', label: '待发货' },
  { value: 'PENDING_RECEIPT', label: '待收货' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'AFTER_SALE', label: '售后中' },
  { value: 'REFUNDED', label: '已退款' },
  { value: 'CANCELLED', label: '已取消' },
]

onMounted(() => {
  loadOrders()
  loadSales()
})

watch(orderStatus, () => {
  orderPage.value = 1
  loadOrders()
})

watch(saleStatus, () => {
  salePage.value = 1
  loadSales()
})

async function loadOrders() {
  ordersLoading.value = true
  try {
    const result = await fetchAdminOrders({
      status: orderStatus.value,
      keyword: orderKeyword.value.trim(),
      page: orderPage.value,
      size: ORDER_PAGE_SIZE,
    })
    orders.value = result.items
    orderTotal.value = result.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '订单加载失败')
  } finally {
    ordersLoading.value = false
  }
}

async function loadSales() {
  salesLoading.value = true
  try {
    const result = await fetchAdminAfterSales({
      status: saleStatus.value,
      keyword: saleKeyword.value.trim(),
      page: salePage.value,
      size: SALE_PAGE_SIZE,
    })
    afterSales.value = result.items
    saleTotal.value = result.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '售后加载失败')
  } finally {
    salesLoading.value = false
  }
}

function searchOrders() {
  orderPage.value = 1
  loadOrders()
}

function searchSales() {
  salePage.value = 1
  loadSales()
}

function openOrder(order: Order) {
  currentOrder.value = order
  orderDetailVisible.value = true
}

function openSale(sale: AfterSale) {
  currentSale.value = sale
  saleDetailVisible.value = true
}

function changeOrderPage(next: number) {
  orderPage.value = next
  loadOrders()
}

function changeSalePage(next: number) {
  salePage.value = next
  loadSales()
}
</script>

<template>
  <div class="orders-page">
    <header class="page-heading">
      <div>
        <p class="eyebrow">TRADE OVERSIGHT</p>
        <h1>订单与售后监管</h1>
        <p class="heading-sub">
          管理员只读查看全量订单与售后；不提供修改金额、订单状态、售后状态或触发发货/退款的入口。
        </p>
      </div>
    </header>

    <el-alert
      type="info"
      show-icon
      :closable="false"
      title="只读监管"
      description="所有交易与售后操作仍由消费者和商家按状态机完成；管理端仅用于核对与治理。"
    />

    <div class="tab-bar">
      <button type="button" :class="{ active: activeTab === 'orders' }" @click="activeTab = 'orders'">
        全量订单
      </button>
      <button
        type="button"
        :class="{ active: activeTab === 'afterSales' }"
        @click="activeTab = 'afterSales'"
      >
        全量售后
      </button>
    </div>

    <template v-if="activeTab === 'orders'">
      <div class="toolbar">
        <div class="filter-row">
          <el-input
            v-model="orderKeyword"
            placeholder="搜索订单号、收货人或手机号"
            clearable
            @keyup.enter="searchOrders"
          >
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-select v-model="orderStatus" placeholder="全部状态" style="width: 150px">
            <el-option
              v-for="option in orderStatusOptions"
              :key="option.value"
              :label="option.label"
              :value="option.value"
            />
          </el-select>
          <el-button plain @click="searchOrders">查询</el-button>
        </div>
        <el-button text :loading="ordersLoading" @click="loadOrders">
          <el-icon><Refresh /></el-icon>
          刷新
        </el-button>
      </div>

      <section class="panel" v-loading="ordersLoading">
        <el-empty v-if="!ordersLoading && orders.length === 0" description="暂无订单" />
        <el-table v-else :data="orders" row-key="orderNo">
          <el-table-column prop="orderNo" label="订单号" min-width="190" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="orderStatusTagType(row.status)" effect="plain">{{ row.statusLabel }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="金额" width="110">
            <template #default="{ row }">{{ formatPrice(row.totalCents) }}</template>
          </el-table-column>
          <el-table-column label="收货人" min-width="160">
            <template #default="{ row }">
              <div class="stack">
                <strong>{{ row.receiver }}</strong>
                <span>{{ row.phone }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="商品数" width="80">
            <template #default="{ row }">
              {{ row.items.reduce((sum: number, item: { quantity: number }) => sum + item.quantity, 0) }}
            </template>
          </el-table-column>
          <el-table-column label="下单时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="90" fixed="right">
            <template #default="{ row }">
              <el-button text size="small" @click="openOrder(row as Order)">查看</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div v-if="orderTotal > ORDER_PAGE_SIZE" class="pagination">
          <el-pagination
            background
            layout="prev, pager, next"
            :page-size="ORDER_PAGE_SIZE"
            :total="orderTotal"
            :current-page="orderPage"
            @current-change="changeOrderPage"
          />
        </div>
      </section>
    </template>

    <template v-else>
      <div class="toolbar">
        <div class="filter-row">
          <el-input
            v-model="saleKeyword"
            placeholder="搜索售后单号或订单号"
            clearable
            @keyup.enter="searchSales"
          >
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-select v-model="saleStatus" placeholder="全部状态" style="width: 160px">
            <el-option
              v-for="option in afterSaleStatusOptions"
              :key="option.value"
              :label="option.label"
              :value="option.value"
            />
          </el-select>
          <el-button plain @click="searchSales">查询</el-button>
        </div>
        <el-button text :loading="salesLoading" @click="loadSales">
          <el-icon><Refresh /></el-icon>
          刷新
        </el-button>
      </div>

      <section class="panel" v-loading="salesLoading">
        <el-empty v-if="!salesLoading && afterSales.length === 0" description="暂无售后单" />
        <el-table v-else :data="afterSales" row-key="afterSaleNo">
          <el-table-column prop="afterSaleNo" label="售后单号" min-width="190" />
          <el-table-column prop="orderNo" label="订单号" min-width="190" />
          <el-table-column prop="typeLabel" label="类型" width="100" />
          <el-table-column label="状态" width="130">
            <template #default="{ row }">
              <el-tag :type="afterSaleStatusTagType(row.status)" effect="plain">
                {{ row.statusLabel }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="退款金额" width="110">
            <template #default="{ row }">{{ formatPrice(row.refundAmountCents) }}</template>
          </el-table-column>
          <el-table-column label="申请时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="90" fixed="right">
            <template #default="{ row }">
              <el-button text size="small" @click="openSale(row as AfterSale)">查看</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div v-if="saleTotal > SALE_PAGE_SIZE" class="pagination">
          <el-pagination
            background
            layout="prev, pager, next"
            :page-size="SALE_PAGE_SIZE"
            :total="saleTotal"
            :current-page="salePage"
            @current-change="changeSalePage"
          />
        </div>
      </section>
    </template>

    <el-dialog v-model="orderDetailVisible" title="订单详情（只读）" width="720px" destroy-on-close>
      <template v-if="currentOrder">
        <div class="detail-head">
          <span class="mono">{{ currentOrder.orderNo }}</span>
          <el-tag :type="orderStatusTagType(currentOrder.status)" effect="plain">
            {{ currentOrder.statusLabel }}
          </el-tag>
        </div>
        <div class="detail-grid">
          <div><span>下单时间</span><strong>{{ formatDateTime(currentOrder.createdAt) }}</strong></div>
          <div><span>支付时间</span><strong>{{ formatDateTime(currentOrder.paidAt) }}</strong></div>
          <div><span>发货时间</span><strong>{{ formatDateTime(currentOrder.shippedAt) }}</strong></div>
          <div><span>完成时间</span><strong>{{ formatDateTime(currentOrder.completedAt) }}</strong></div>
          <div><span>收货人</span><strong>{{ currentOrder.receiver }} · {{ currentOrder.phone }}</strong></div>
          <div><span>地址</span><strong>{{ currentOrder.addressLine }}</strong></div>
          <div><span>物流</span><strong>{{ currentOrder.logisticsCompany || '—' }} {{ currentOrder.logisticsNo || '' }}</strong></div>
          <div><span>用户 / 店铺</span><strong>#{{ currentOrder.userId }} / #{{ currentOrder.shopId }}</strong></div>
        </div>
        <div class="detail-items">
          <div v-for="item in currentOrder.items" :key="item.id" class="detail-item">
            <img :src="item.mainImage" :alt="item.spuTitle" />
            <div>
              <strong>{{ item.spuTitle }}</strong>
              <span>{{ item.skuName }} · {{ formatPrice(item.priceCents) }} × {{ item.quantity }}</span>
              <span v-if="item.reviewed" class="reviewed-note">已评价</span>
            </div>
            <strong>{{ formatPrice(item.subtotalCents) }}</strong>
          </div>
        </div>
        <div class="detail-total">合计 <strong>{{ formatPrice(currentOrder.totalCents) }}</strong></div>
      </template>
    </el-dialog>

    <el-dialog v-model="saleDetailVisible" title="售后详情（只读）" width="760px" destroy-on-close>
      <template v-if="currentSale">
        <div class="detail-head">
          <span class="mono">{{ currentSale.afterSaleNo }}</span>
          <el-tag :type="afterSaleStatusTagType(currentSale.status)" effect="plain">
            {{ currentSale.statusLabel }}
          </el-tag>
        </div>
        <div class="detail-grid">
          <div><span>订单号</span><strong>{{ currentSale.orderNo }}</strong></div>
          <div><span>类型</span><strong>{{ currentSale.typeLabel }}</strong></div>
          <div><span>退款金额</span><strong>{{ formatPrice(currentSale.refundAmountCents) }}</strong></div>
          <div><span>申请时间</span><strong>{{ formatDateTime(currentSale.createdAt) }}</strong></div>
          <div><span>申请原因</span><strong>{{ currentSale.reason }}</strong></div>
          <div><span>拒绝原因</span><strong>{{ currentSale.rejectReason || '—' }}</strong></div>
          <div><span>退货物流</span><strong>{{ currentSale.returnLogisticsCompany || '—' }} {{ currentSale.returnLogisticsNo || '' }}</strong></div>
          <div><span>补发物流</span><strong>{{ currentSale.reshipLogisticsCompany || '—' }} {{ currentSale.reshipLogisticsNo || '' }}</strong></div>
          <div><span>换出 SKU</span><strong>{{ currentSale.exchangeSkuName || '—' }} {{ currentSale.exchangeQuantity ? `× ${currentSale.exchangeQuantity}` : '' }}</strong></div>
          <div><span>收货人</span><strong>{{ currentSale.receiver }} · {{ currentSale.phone }}</strong></div>
        </div>
        <div class="detail-items">
          <div v-for="item in currentSale.items" :key="item.id" class="detail-item">
            <img :src="item.mainImage" :alt="item.spuTitle" />
            <div>
              <strong>{{ item.spuTitle }}</strong>
              <span>{{ item.skuName }} · {{ formatPrice(item.priceCents) }} × {{ item.quantity }}</span>
            </div>
            <strong>{{ formatPrice(item.subtotalCents) }}</strong>
          </div>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.orders-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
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

.tab-bar {
  display: flex;
  gap: 8px;
  padding: 14px 0;
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}

.tab-bar button {
  padding: 8px 16px;
  font: inherit;
  font-size: 12px;
  color: var(--muted);
  background: transparent;
  border: 1px solid var(--line);
  border-radius: 999px;
  cursor: pointer;
}

.tab-bar button:hover,
.tab-bar button.active {
  color: #f6f1e6;
  background: var(--brand);
  border-color: var(--brand);
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
}

.filter-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.filter-row .el-input {
  width: 260px;
}

.panel {
  padding: 20px;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.stack {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.stack strong {
  font-size: 12px;
}

.stack span {
  font-size: 10px;
  color: var(--muted);
}

.pagination {
  display: flex;
  justify-content: center;
  padding-top: 16px;
}

.detail-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 14px;
  margin-bottom: 14px;
  border-bottom: 1px solid var(--line);
}

.mono {
  font-family: var(--mono);
  font-size: 13px;
}

.detail-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px 18px;
  margin-bottom: 16px;
}

.detail-grid div {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding: 7px 0;
  font-size: 11px;
  border-bottom: 1px solid rgba(227, 222, 209, 0.6);
}

.detail-grid span {
  flex: 0 0 auto;
  color: var(--muted);
}

.detail-grid strong {
  font-weight: 500;
  text-align: right;
}

.detail-items {
  display: flex;
  flex-direction: column;
}

.detail-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 0;
  border-bottom: 1px solid rgba(227, 222, 209, 0.6);
}

.detail-item img {
  width: 56px;
  height: 46px;
  object-fit: cover;
  border-radius: 8px;
  background: #e8e1d3;
}

.detail-item div {
  display: flex;
  flex-direction: column;
  gap: 3px;
  flex: 1;
}

.detail-item div strong {
  font-size: 12px;
}

.detail-item div span {
  font-size: 10px;
  color: var(--muted);
}

.reviewed-note {
  color: var(--brand) !important;
}

.detail-total {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  padding-top: 14px;
  font-size: 12px;
  color: var(--muted);
}

.detail-total strong {
  font-size: 20px;
  color: var(--accent);
}

@media (max-width: 680px) {
  .filter-row {
    width: 100%;
  }

  .filter-row .el-input {
    flex: 1;
    width: auto;
  }

  .detail-grid {
    grid-template-columns: 1fr;
  }
}
</style>
