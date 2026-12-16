<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  Box,
  ChatDotRound,
  DataLine,
  RefreshLeft,
  Tickets,
} from '@element-plus/icons-vue'
import EChartBox from '../../components/EChartBox.vue'
import QuickPickupBar from '../../components/QuickPickupBar.vue'
import { fetchMerchantInventory, fetchMerchantOverview } from '../../api/merchantCatalog'
import type { MerchantOverview } from '../../types'
import type { ECOption } from '../../utils/echarts'
import { formatPrice } from '../../utils/format'

const overview = ref<MerchantOverview | null>(null)
const lowStock = ref(0)
const soldOut = ref(0)
const loading = ref(false)

const orderStatusEntries = computed(() => {
  if (!overview.value) return []
  return [
    { name: '待发货', value: overview.value.pendingShipmentOrders, color: '#1f6f5c' },
    { name: '待收货', value: overview.value.pendingReceiptOrders, color: '#d4a259' },
    { name: '已完成', value: overview.value.completedOrders, color: '#5c8f7d' },
    { name: '已退款', value: overview.value.refundedOrders, color: '#7b938b' },
    { name: '售后中', value: overview.value.activeAfterSales, color: '#c97a43' },
  ].filter((item) => item.value > 0)
})

const orderDonutOption = computed<ECOption>(() => ({
  tooltip: {
    trigger: 'item',
    backgroundColor: 'rgba(255, 255, 255, 0.96)',
    borderColor: '#e6ebe8',
    borderWidth: 1,
    padding: [10, 14],
    textStyle: { color: '#1c2a27', fontSize: 12 },
    extraCssText: 'border-radius: 12px; box-shadow: 0 14px 32px rgba(21, 77, 64, 0.12);',
    formatter: '{b}：{c} 单 ({d}%)',
  },
  legend: {
    orient: 'vertical',
    right: 6,
    top: 'middle',
    textStyle: { color: '#5f6d66', fontSize: 12 },
  },
  series: [
    {
      name: '订单状态',
      type: 'pie',
      radius: ['48%', '74%'],
      center: ['36%', '50%'],
      avoidLabelOverlap: true,
      itemStyle: {
        borderColor: '#ffffff',
        borderWidth: 2,
      },
      label: { show: false },
      data: orderStatusEntries.value.map((item) => ({
        name: item.name,
        value: item.value,
        itemStyle: { color: item.color },
      })),
    },
  ],
}))

const stockAlertTotal = computed(() => lowStock.value + soldOut.value)
const lowStockPercent = computed(() =>
  stockAlertTotal.value === 0 ? 0 : Math.round((lowStock.value / stockAlertTotal.value) * 100),
)
const soldOutPercent = computed(() =>
  stockAlertTotal.value === 0 ? 0 : 100 - lowStockPercent.value,
)

const quickLinks = [
  { to: '/merchant/orders', label: '订单处理', desc: '发货、查看买家与物流', icon: Tickets },
  { to: '/merchant/after-sales', label: '售后处理', desc: '审核、收货、补发与退款', icon: RefreshLeft },
  { to: '/merchant/inventory', label: '库存管理', desc: '调整库存、查看变更记录', icon: Box },
  { to: '/merchant/reviews', label: '评价回复', desc: '查看本店评价并回复', icon: ChatDotRound },
]

onMounted(load)

async function load() {
  loading.value = true
  try {
    const [overviewResult, lowResult, outResult] = await Promise.allSettled([
      fetchMerchantOverview(),
      fetchMerchantInventory({ stockState: 'LOW', page: 1, size: 1 }),
      fetchMerchantInventory({ stockState: 'OUT', page: 1, size: 1 }),
    ])
    if (overviewResult.status === 'fulfilled') {
      overview.value = overviewResult.value
    } else {
      ElMessage.error(overviewResult.reason instanceof Error
        ? overviewResult.reason.message
        : '经营概览加载失败')
    }
    lowStock.value = lowResult.status === 'fulfilled' ? lowResult.value.total : 0
    soldOut.value = outResult.status === 'fulfilled' ? outResult.value.total : 0
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="overview-page" v-loading="loading">
    <header class="page-heading">
      <div>
        <p class="eyebrow">STORE OVERVIEW</p>
        <h1>经营概览</h1>
        <p class="heading-sub">本店成交、订单、售后与评价的实时汇总；从这里进入各处理页面。</p>
      </div>
      <el-button text :loading="loading" @click="load">
        <el-icon><DataLine /></el-icon>
        刷新数据
      </el-button>
    </header>

    <QuickPickupBar @checked-in="load" />

    <template v-if="overview">
      <section class="stat-grid">
        <article class="stat accent">
          <div class="stat-top">
            <span>成交金额（已支付未退款）</span>
            <span class="stat-icon accent-icon"><el-icon><DataLine /></el-icon></span>
          </div>
          <strong class="tabular-nums">{{ formatPrice(overview.revenueCents) }}</strong>
          <small class="tabular-nums">已完成 {{ overview.completedOrders }} · 已退款 {{ overview.refundedOrders }}</small>
        </article>
        <article class="stat">
          <div class="stat-top">
            <span>本店订单</span>
            <span class="stat-icon green"><el-icon><Tickets /></el-icon></span>
          </div>
          <strong class="tabular-nums">{{ overview.totalOrders }}</strong>
          <small class="tabular-nums">待发货 {{ overview.pendingShipmentOrders }} · 待收货 {{ overview.pendingReceiptOrders }}</small>
        </article>
        <article class="stat">
          <div class="stat-top">
            <span>进行中售后</span>
            <span class="stat-icon amber"><el-icon><RefreshLeft /></el-icon></span>
          </div>
          <strong class="tabular-nums">{{ overview.activeAfterSales }}</strong>
          <small>需要及时审核与处理</small>
        </article>
        <article class="stat">
          <div class="stat-top">
            <span>评价 / 待回复</span>
            <span class="stat-icon sage"><el-icon><ChatDotRound /></el-icon></span>
          </div>
          <strong class="tabular-nums">{{ overview.totalReviews }} / {{ overview.unrepliedReviews }}</strong>
          <small>每条评价只能回复一次</small>
        </article>
      </section>

      <section class="visual-grid">
        <div class="panel">
          <div class="panel-heading">
            <div>
              <p class="eyebrow">ORDER DISTRIBUTION</p>
              <h2>订单状态分布</h2>
            </div>
            <span class="count-note">共 {{ overview.totalOrders }} 单</span>
          </div>
          <el-empty v-if="orderStatusEntries.length === 0" description="暂无订单分布数据" :image-size="64" />
          <EChartBox v-else :option="orderDonutOption" height="220px" />
        </div>

        <div class="panel inventory-panel">
          <div class="panel-heading">
            <div>
              <p class="eyebrow">INVENTORY ALERT</p>
              <h2>库存预警</h2>
            </div>
            <span class="count-note">待处理 {{ stockAlertTotal }} 项</span>
          </div>
          <div class="alert-grid">
            <RouterLink to="/merchant/inventory" class="alert-card low">
              <span>低库存 SKU（1—5 件）</span>
              <strong class="tabular-nums">{{ lowStock }}</strong>
              <small>去库存页筛选并补货 →</small>
            </RouterLink>
            <RouterLink to="/merchant/inventory" class="alert-card out">
              <span>已售罄 SKU</span>
              <strong class="tabular-nums">{{ soldOut }}</strong>
              <small>售罄商品消费者不可下单 →</small>
            </RouterLink>
          </div>
          <div class="stock-meter">
            <div class="stock-meter-head">
              <span>预警结构</span>
              <small v-if="stockAlertTotal === 0">库存充足，暂无预警</small>
              <small v-else>低库存 {{ lowStockPercent }}% · 已售罄 {{ soldOutPercent }}%</small>
            </div>
            <div class="stock-meter-track">
              <div
                v-if="lowStock > 0"
                class="stock-meter-low"
                :style="{ width: `${lowStockPercent}%` }"
              ></div>
              <div
                v-if="soldOut > 0"
                class="stock-meter-out"
                :style="{ width: `${soldOutPercent}%` }"
              ></div>
            </div>
          </div>
        </div>
      </section>
    </template>

    <section class="panel">
      <div class="panel-heading">
        <div>
          <p class="eyebrow">QUICK ACTIONS</p>
          <h2>待办入口</h2>
        </div>
      </div>
      <div class="quick-grid">
        <RouterLink v-for="link in quickLinks" :key="link.to" :to="link.to" class="quick-card">
          <el-icon :size="22"><component :is="link.icon" /></el-icon>
          <div>
            <strong>{{ link.label }}</strong>
            <span>{{ link.desc }}</span>
          </div>
        </RouterLink>
      </div>
    </section>
  </div>
</template>

<style scoped>
.overview-page {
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

.page-heading h1 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: clamp(28px, 3.6vw, 40px);
  letter-spacing: -0.02em;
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

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.stat {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 20px;
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-xs);
}

.stat.accent {
  color: #f6f1e6;
  background: linear-gradient(145deg, #164b3e, #1f6f5c);
  border-color: transparent;
  box-shadow: var(--shadow-sm);
}

.stat-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.stat-icon {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  flex: 0 0 auto;
  border-radius: 9px;
  font-size: 15px;
}

.stat-icon.green {
  color: var(--brand-deep);
  background: #e8f3ee;
}

.stat-icon.amber {
  color: #b45b25;
  background: #fdf1e7;
}

.stat-icon.sage {
  color: #516b62;
  background: #edf2ef;
}

.stat-icon.accent-icon {
  color: #f6f3ea;
  background: rgba(255, 255, 255, 0.16);
}

.stat span,
.stat small {
  font-size: 12px;
  color: var(--muted);
}

.stat.accent span,
.stat.accent small {
  color: rgba(246, 241, 230, 0.78);
}

.stat strong {
  font-size: 30px;
  line-height: 1.1;
  letter-spacing: -0.02em;
}

.visual-grid {
  display: grid;
  grid-template-columns: 1.15fr 1fr;
  gap: 14px;
}

.inventory-panel {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 14px;
}

.panel-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.count-note {
  font-size: 11px;
  color: var(--muted);
}

.stock-meter {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.stock-meter-head {
  display: flex;
  justify-content: space-between;
  font-size: 11px;
  color: var(--muted);
}

.stock-meter-track {
  display: flex;
  overflow: hidden;
  height: 8px;
  background: #ede8dc;
  border-radius: 999px;
}

.stock-meter-low {
  height: 100%;
  background: #d4a259;
  transition: width 0.3s var(--ease-out);
}

.stock-meter-out {
  height: 100%;
  background: #c97a43;
  transition: width 0.3s var(--ease-out);
}

.alert-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.alert-card {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 16px 18px;
  text-decoration: none;
  background: #f8faf9;
  border: 1px solid #e4eae6;
  border-radius: 14px;
  transition:
    transform 0.2s var(--ease-out),
    border-color 0.2s var(--ease-out),
    box-shadow 0.2s var(--ease-out);
}

.alert-card span,
.alert-card small {
  font-size: 12px;
  color: var(--muted);
}

.alert-card strong {
  font-size: 26px;
  color: var(--ink);
}

.alert-card.low strong {
  color: #b47824;
}

.alert-card.out strong {
  color: #b45b25;
}

.alert-card:hover {
  border-color: var(--brand);
  box-shadow: var(--shadow-xs);
  transform: translateY(-2px);
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.quick-card {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 16px;
  color: var(--ink);
  text-decoration: none;
  background: #f8faf9;
  border: 1px solid #e4eae6;
  border-radius: 14px;
  transition:
    transform 0.2s var(--ease-out),
    border-color 0.2s var(--ease-out),
    box-shadow 0.2s var(--ease-out);
}

.quick-card:hover {
  border-color: var(--brand);
  box-shadow: var(--shadow-xs);
  transform: translateY(-2px);
}

.quick-card :deep(.el-icon) {
  color: var(--brand);
}

.quick-card div {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.quick-card strong {
  font-size: 13px;
}

.quick-card span {
  font-size: 12px;
  color: var(--muted);
}

.panel {
  padding: 22px;
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-xs);
}

.panel-heading h2 {
  margin: 0;
  font-size: 20px;
}

@media (max-width: 1000px) {
  .stat-grid,
  .quick-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .visual-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .page-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .stat-grid,
  .alert-grid,
  .quick-grid {
    grid-template-columns: 1fr;
  }
}
</style>
