<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Download, Refresh } from '@element-plus/icons-vue'
import { exportOperationLogs, fetchAdminOverview, fetchOperationLogs } from '../../api/admin'
import type { AdminOverview, OperationLog } from '../../types'
import {
  afterSaleStatusLabels,
  formatDateTime,
  formatPrice,
  orderStatusLabels,
} from '../../utils/format'

const overview = ref<AdminOverview | null>(null)
const loading = ref(false)

const action = ref('')
const dateRange = ref<[string, string] | null>(null)
const page = ref(1)
const total = ref(0)
const logs = ref<OperationLog[]>([])
const logsLoading = ref(false)
const exporting = ref(false)
const PAGE_SIZE = 20

const actionOptions = [
  { value: '', label: '全部治理动作' },
  { value: 'DISABLE_USER', label: '禁用账号' },
  { value: 'RESTORE_USER', label: '恢复账号' },
  { value: 'RESET_PASSWORD', label: '重置密码' },
  { value: 'CREATE_MERCHANT', label: '创建商家账号' },
  { value: 'CREATE_CATEGORY', label: '新增分类' },
  { value: 'UPDATE_CATEGORY', label: '编辑分类' },
  { value: 'FORCE_OFF_PRODUCT', label: '强制下架商品' },
  { value: 'RESTORE_PRODUCT', label: '恢复商品' },
  { value: 'HIDE_REVIEW', label: '隐藏评价' },
  { value: 'HANDLE_REPORT', label: '处理举报' },
]

const orderDistribution = computed(() => {
  if (!overview.value) return []
  const totalCount = overview.value.totalOrders || 1
  return Object.entries(overview.value.ordersByStatus)
    .map(([status, count]) => ({
      label: orderStatusLabels[status as keyof typeof orderStatusLabels] ?? status,
      count,
      percent: Math.round((count / totalCount) * 100),
    }))
    .filter((item) => item.count > 0)
})

const afterSaleDistribution = computed(() => {
  if (!overview.value) return []
  const totalCount = overview.value.totalAfterSales || 1
  return Object.entries(overview.value.afterSalesByStatus)
    .map(([status, count]) => ({
      label: afterSaleStatusLabels[status as keyof typeof afterSaleStatusLabels] ?? status,
      count,
      percent: Math.round((count / totalCount) * 100),
    }))
    .filter((item) => item.count > 0)
})

onMounted(() => {
  loadOverview()
  loadLogs()
})

watch([action, dateRange], () => {
  page.value = 1
  loadLogs()
})

async function loadOverview() {
  loading.value = true
  try {
    overview.value = await fetchAdminOverview()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '平台数据加载失败')
  } finally {
    loading.value = false
  }
}

async function loadLogs() {
  logsLoading.value = true
  try {
    const result = await fetchOperationLogs({
      action: action.value,
      from: dateRange.value?.[0],
      to: dateRange.value?.[1],
      page: page.value,
      size: PAGE_SIZE,
    })
    logs.value = result.items
    total.value = result.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '操作日志加载失败')
  } finally {
    logsLoading.value = false
  }
}

function changeLogPage(next: number) {
  page.value = next
  loadLogs()
}

async function exportLogs() {
  exporting.value = true
  try {
    const blob = await exportOperationLogs({
      action: action.value,
      from: dateRange.value?.[0],
      to: dateRange.value?.[1],
    })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `operation-logs-${new Date().toISOString().slice(0, 10)}.csv`
    document.body.appendChild(link)
    link.click()
    link.remove()
    URL.revokeObjectURL(url)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '导出失败')
  } finally {
    exporting.value = false
  }
}
</script>

<template>
  <div class="insights-page">
    <header class="page-heading">
      <div>
        <p class="eyebrow">PLATFORM DATA & AUDIT</p>
        <h1>平台数据与操作日志</h1>
        <p class="heading-sub">聚合平台账号、商品、订单、售后与评价数据；治理动作只读留痕，不可删除或修改。</p>
      </div>
      <el-button text :loading="loading" @click="loadOverview">
        <el-icon><Refresh /></el-icon>
        刷新数据
      </el-button>
    </header>

    <section v-if="overview" class="stat-grid">
      <article class="stat">
        <span>消费者 / 商家</span>
        <strong>{{ overview.consumers }} / {{ overview.merchants }}</strong>
        <small>禁用账号 {{ overview.disabledUsers }}</small>
      </article>
      <article class="stat">
        <span>商品状态</span>
        <strong>{{ overview.productsOnSale }} 在售</strong>
        <small>下架 {{ overview.productsOffSale }} · 强制下架 {{ overview.productsForcedOff }}</small>
      </article>
      <article class="stat">
        <span>订单与售后</span>
        <strong>{{ overview.totalOrders }} / {{ overview.totalAfterSales }}</strong>
        <small>成交金额 {{ formatPrice(overview.revenueCents) }}</small>
      </article>
      <article class="stat">
        <span>评价与举报</span>
        <strong>{{ overview.totalReviews }} / {{ overview.pendingReports }}</strong>
        <small>已隐藏评价 {{ overview.hiddenReviews }} 条</small>
      </article>
    </section>

    <div class="distribution-grid">
      <section class="panel">
        <div class="panel-heading">
          <div>
            <p class="eyebrow">ORDER STATUS</p>
            <h2>订单状态分布</h2>
          </div>
          <span class="count-note">共 {{ overview?.totalOrders ?? 0 }} 单</span>
        </div>
        <el-empty v-if="orderDistribution.length === 0" description="暂无订单" />
        <div v-else class="bar-list">
          <div v-for="item in orderDistribution" :key="item.label" class="bar-row">
            <span class="bar-label">{{ item.label }}</span>
            <div class="bar-track">
              <div class="bar-fill" :style="{ width: `${Math.max(item.percent, 3)}%` }"></div>
            </div>
            <strong>{{ item.count }}</strong>
          </div>
        </div>
      </section>

      <section class="panel">
        <div class="panel-heading">
          <div>
            <p class="eyebrow">AFTER-SALE STATUS</p>
            <h2>售后状态分布</h2>
          </div>
          <span class="count-note">共 {{ overview?.totalAfterSales ?? 0 }} 单</span>
        </div>
        <el-empty v-if="afterSaleDistribution.length === 0" description="暂无售后单" />
        <div v-else class="bar-list">
          <div v-for="item in afterSaleDistribution" :key="item.label" class="bar-row">
            <span class="bar-label">{{ item.label }}</span>
            <div class="bar-track">
              <div class="bar-fill sale" :style="{ width: `${Math.max(item.percent, 3)}%` }"></div>
            </div>
            <strong>{{ item.count }}</strong>
          </div>
        </div>
      </section>
    </div>

    <section class="panel" v-loading="logsLoading">
      <div class="panel-heading">
        <div>
          <p class="eyebrow">AUDIT TRAIL</p>
          <h2>操作日志</h2>
        </div>
        <div class="log-tools">
          <el-select v-model="action" placeholder="全部治理动作" style="width: 180px">
            <el-option
              v-for="option in actionOptions"
              :key="option.value"
              :label="option.label"
              :value="option.value"
            />
          </el-select>
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 250px"
          />
          <el-button text :loading="exporting" @click="exportLogs">
            <el-icon><Download /></el-icon>
            导出 CSV
          </el-button>
          <el-button text :loading="logsLoading" @click="loadLogs">
            <el-icon><Refresh /></el-icon>
          </el-button>
        </div>
      </div>

      <el-empty v-if="!logsLoading && logs.length === 0" description="暂无治理动作" />
      <el-table v-else :data="logs" row-key="id" size="small">
        <el-table-column label="动作" width="130">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ row.actionLabel }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="targetType" label="对象类型" width="100" />
        <el-table-column label="对象" min-width="200">
          <template #default="{ row }">
            <div class="log-target">
              <strong>{{ row.targetName || '—' }}</strong>
              <span v-if="row.targetId">#{{ row.targetId }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="reason" label="原因" min-width="200" show-overflow-tooltip />
        <el-table-column prop="operatorName" label="操作者" width="110" />
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
      </el-table>

      <div v-if="total > PAGE_SIZE" class="pagination">
        <el-pagination
          background
          layout="prev, pager, next"
          :page-size="PAGE_SIZE"
          :total="total"
          :current-page="page"
          @current-change="changeLogPage"
        />
      </div>
    </section>
  </div>
</template>

<style scoped>
.insights-page {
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
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 14px;
}

.stat span {
  font-size: 11px;
  color: var(--muted);
}

.stat strong {
  font-size: 24px;
  letter-spacing: -0.02em;
}

.stat small {
  font-size: 10px;
  color: #9a9587;
}

.distribution-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.panel {
  padding: 20px;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.panel-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}

.panel-heading h2 {
  margin: 0;
  font-size: 20px;
}

.count-note {
  font-size: 11px;
  color: var(--muted);
}

.bar-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.bar-row {
  display: grid;
  grid-template-columns: 90px 1fr 40px;
  align-items: center;
  gap: 10px;
  font-size: 11px;
}

.bar-label {
  color: var(--muted);
}

.bar-track {
  overflow: hidden;
  height: 8px;
  background: #f0ece1;
  border-radius: 999px;
}

.bar-fill {
  height: 100%;
  background: var(--brand);
  border-radius: 999px;
}

.bar-fill.sale {
  background: var(--accent);
}

.bar-row strong {
  text-align: right;
  font-size: 11px;
}

.log-tools {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: flex-end;
  gap: 6px;
}

.log-target {
  display: flex;
  align-items: baseline;
  gap: 6px;
}

.log-target strong {
  font-size: 12px;
}

.log-target span {
  font-family: var(--mono);
  font-size: 10px;
  color: #9a9587;
}

.pagination {
  display: flex;
  justify-content: center;
  padding-top: 16px;
}

@media (max-width: 1000px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .distribution-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .page-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .stat-grid {
    grid-template-columns: 1fr;
  }

  .panel-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .log-tools {
    width: 100%;
    justify-content: flex-start;
  }
}
</style>
