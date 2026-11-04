<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { fetchAfterSales } from '../../api/afterSale'
import type { AfterSale, AfterSaleStatus } from '../../types'
import {
  afterSaleStatusBadgeClass,
  afterSaleStatusOptions,
  formatDateTime,
  formatPrice,
} from '../../utils/format'

const router = useRouter()

const status = ref<AfterSaleStatus | ''>('')
const list = ref<AfterSale[]>([])
const total = ref(0)
const page = ref(1)
const loading = ref(false)

const PAGE_SIZE = 6

onMounted(load)

watch(status, () => {
  page.value = 1
  load()
})

async function load() {
  loading.value = true
  try {
    const result = await fetchAfterSales(status.value, page.value, PAGE_SIZE)
    list.value = result.items
    total.value = result.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '售后加载失败')
  } finally {
    loading.value = false
  }
}

function changePage(nextPage: number) {
  page.value = nextPage
  load()
}

function goDetail(afterSale: AfterSale) {
  router.push({ name: 'shop-after-sale-detail', params: { afterSaleNo: afterSale.afterSaleNo } })
}
</script>

<template>
  <div class="after-sale-page">
    <header class="page-heading">
      <div>
        <p class="eyebrow">AFTER-SALES</p>
        <h1>我的售后</h1>
        <p class="heading-sub">查看三种售后的进度、退货物流和结果。</p>
      </div>
      <el-button text :loading="loading" @click="load">
        <el-icon><Refresh /></el-icon>
        刷新
      </el-button>
    </header>

    <div class="status-tabs">
      <button
        v-for="option in afterSaleStatusOptions"
        :key="option.value"
        type="button"
        class="status-chip"
        :class="{ active: status === option.value }"
        @click="status = option.value"
      >
        {{ option.label }}
      </button>
    </div>

    <div v-loading="loading" class="sale-list">
      <el-empty v-if="!loading && list.length === 0" description="这里还没有售后记录">
        <el-button type="primary" plain @click="router.push('/shop/orders')">去我的订单</el-button>
      </el-empty>

      <article v-for="item in list" :key="item.afterSaleNo" class="sale-card">
        <header class="sale-head">
          <div>
            <span class="sale-no">{{ item.afterSaleNo }}</span>
            <span class="sale-time">{{ formatDateTime(item.createdAt) }}</span>
          </div>
          <div class="sale-tags">
            <span class="sale-badge type">{{ item.typeLabel }}</span>
            <span class="sale-badge" :class="afterSaleStatusBadgeClass(item.status)">
              {{ item.statusLabel }}
            </span>
          </div>
        </header>

        <div class="sale-body">
          <div class="sale-meta">
            <span>店铺 {{ item.shopName || `#${item.shopId}` }}</span>
            <span>订单 {{ item.orderNo }}</span>
            <span>原因：{{ item.reason }}</span>
          </div>
          <div class="sale-items">
            <div v-for="orderItem in item.items" :key="`${orderItem.skuId}-${orderItem.spuTitle}`" class="sale-item">
              <img :src="orderItem.mainImage" :alt="orderItem.spuTitle" />
              <span>{{ orderItem.spuTitle }} · {{ orderItem.skuName }} × {{ orderItem.quantity }}</span>
            </div>
          </div>
        </div>

        <footer class="sale-foot">
          <div>
            <span>退款金额</span>
            <strong>{{ formatPrice(item.refundAmountCents) }}</strong>
          </div>
          <el-button type="primary" plain @click="goDetail(item)">查看进度</el-button>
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
.after-sale-page {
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

.status-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding: 14px 0;
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}

.status-chip {
  padding: 8px 13px;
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

.sale-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-height: 200px;
}

.sale-card {
  overflow: hidden;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--line);
  border-radius: 16px;
}

.sale-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 13px 18px;
  background: rgba(246, 243, 234, 0.6);
  border-bottom: 1px solid var(--line);
}

.sale-head > div:first-child {
  display: flex;
  align-items: baseline;
  gap: 14px;
}

.sale-no {
  font-family: var(--mono);
  font-size: 12px;
}

.sale-time {
  font-size: 11px;
  color: #9a9587;
}

.sale-tags {
  display: flex;
  gap: 6px;
}

.sale-body {
  padding: 14px 18px;
}

.sale-meta {
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 11px;
  color: var(--muted);
}

.sale-items {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 12px;
}

.sale-item {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 11px;
  color: var(--muted);
}

.sale-item img {
  width: 48px;
  height: 38px;
  object-fit: cover;
  border-radius: 7px;
  background: #e8e1d3;
}

.sale-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 13px 18px;
  background: rgba(251, 250, 246, 0.6);
  border-top: 1px solid var(--line);
}

.sale-foot div {
  display: flex;
  align-items: baseline;
  gap: 10px;
  font-size: 11px;
  color: var(--muted);
}

.sale-foot strong {
  font-size: 20px;
  color: var(--accent);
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

  .sale-head {
    align-items: flex-start;
    flex-direction: column;
  }

  .sale-head > div:first-child {
    flex-direction: column;
    gap: 4px;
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
