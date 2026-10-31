<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  Box,
  ChatDotRound,
  DataLine,
  RefreshLeft,
  Tickets,
} from '@element-plus/icons-vue'
import { fetchMerchantInventory, fetchMerchantOverview } from '../../api/merchantCatalog'
import type { MerchantOverview } from '../../types'
import { formatPrice } from '../../utils/format'

const overview = ref<MerchantOverview | null>(null)
const lowStock = ref(0)
const soldOut = ref(0)
const loading = ref(false)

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

    <template v-if="overview">
      <section class="stat-grid">
        <article class="stat accent">
          <span>成交金额（已支付未退款）</span>
          <strong>{{ formatPrice(overview.revenueCents) }}</strong>
          <small>已完成 {{ overview.completedOrders }} · 已退款 {{ overview.refundedOrders }}</small>
        </article>
        <article class="stat">
          <span>本店订单</span>
          <strong>{{ overview.totalOrders }}</strong>
          <small>待发货 {{ overview.pendingShipmentOrders }} · 待收货 {{ overview.pendingReceiptOrders }}</small>
        </article>
        <article class="stat">
          <span>进行中售后</span>
          <strong>{{ overview.activeAfterSales }}</strong>
          <small>需要及时审核与处理</small>
        </article>
        <article class="stat">
          <span>评价 / 待回复</span>
          <strong>{{ overview.totalReviews }} / {{ overview.unrepliedReviews }}</strong>
          <small>每条评价只能回复一次</small>
        </article>
      </section>

      <section class="alert-grid">
        <RouterLink to="/merchant/inventory" class="alert-card low">
          <span>低库存 SKU（1—5 件）</span>
          <strong>{{ lowStock }}</strong>
          <small>去库存页筛选并补货 →</small>
        </RouterLink>
        <RouterLink to="/merchant/inventory" class="alert-card out">
          <span>已售罄 SKU</span>
          <strong>{{ soldOut }}</strong>
          <small>售罄商品消费者不可下单 →</small>
        </RouterLink>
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

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.stat {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 18px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--line);
  border-radius: 14px;
}

.stat.accent {
  color: #f6f1e6;
  background: var(--brand);
  border-color: var(--brand);
}

.stat span,
.stat small {
  font-size: 11px;
  color: var(--muted);
}

.stat.accent span,
.stat.accent small {
  color: rgba(246, 241, 230, 0.72);
}

.stat strong {
  font-size: 30px;
  line-height: 1.1;
  letter-spacing: -0.03em;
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
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--line);
  border-radius: 14px;
}

.alert-card span,
.alert-card small {
  font-size: 11px;
  color: var(--muted);
}

.alert-card strong {
  font-size: 26px;
  color: var(--ink);
}

.alert-card.low strong {
  color: #b26a2f;
}

.alert-card.out strong {
  color: #c0392b;
}

.alert-card:hover {
  border-color: var(--brand);
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.quick-card {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 16px;
  color: var(--ink);
  text-decoration: none;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 14px;
}

.quick-card:hover {
  border-color: var(--brand);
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
  font-size: 11px;
  color: var(--muted);
}

.panel {
  padding: 20px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--line);
  border-radius: 16px;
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
