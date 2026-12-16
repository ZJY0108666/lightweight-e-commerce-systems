<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import {
  ChatDotRound,
  Download,
  Goods,
  Refresh,
  Tickets,
  UserFilled,
} from '@element-plus/icons-vue'
import EChartBox from '../../components/EChartBox.vue'
import {
  exportOperationLogs,
  fetchAdminOverview,
  fetchAdminTrends,
  fetchLoginAudits,
  fetchOperationLogs,
} from '../../api/admin'
import type { AdminOverview, AdminTrend, LoginAudit, OperationLog } from '../../types'
import type { ECOption } from '../../utils/echarts'
import {
  afterSaleStatusLabels,
  formatDateTime,
  formatPrice,
  orderStatusLabels,
} from '../../utils/format'

const overview = ref<AdminOverview | null>(null)
const loading = ref(false)

function isoDate(date: Date): string {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

const trendEnd = new Date()
const trendStart = new Date(trendEnd)
trendStart.setDate(trendEnd.getDate() - 6)
const trendRange = ref<[string, string]>([isoDate(trendStart), isoDate(trendEnd)])
const trend = ref<AdminTrend | null>(null)
const trendLoading = ref(false)

const trendChartOption = computed<ECOption>(() => {
  const days = trend.value?.daily ?? []
  return {
    tooltip: {
      trigger: 'axis',
      backgroundColor: 'rgba(255, 255, 255, 0.96)',
      borderColor: '#e6ebe8',
      borderWidth: 1,
      padding: [10, 14],
      textStyle: { color: '#1c2a27', fontSize: 12 },
      extraCssText: 'border-radius: 12px; box-shadow: 0 14px 32px rgba(21, 77, 64, 0.12);',
      formatter(params) {
        const list = Array.isArray(params) ? params : [params]
        const idx = list[0]?.dataIndex ?? 0
        const day = days[idx]
        if (!day) return ''
        return [
          `<strong>${day.date}</strong>`,
          `订单数：${day.orders} 单`,
          `成交金额：${formatPrice(day.revenueCents)}`,
          `新增用户：${day.newUsers} 人`,
          `售后单：${day.afterSales} 单`,
        ].join('<br/>')
      },
    },
    legend: {
      top: 0,
      right: 0,
      textStyle: { color: '#5f6d66', fontSize: 12 },
    },
    grid: { left: 42, right: 56, top: 38, bottom: 26 },
    xAxis: {
      type: 'category',
      data: days.map((day) => day.date.slice(5)),
      axisLine: { lineStyle: { color: '#e6ebe8' } },
      axisLabel: { color: '#5f6d66', fontSize: 11 },
    },
    yAxis: [
      {
        type: 'value',
        name: '订单数',
        minInterval: 1,
        nameTextStyle: { color: '#5f6d66', fontSize: 11 },
        splitLine: { lineStyle: { color: '#e6ebe8', type: 'dashed' } },
        axisLabel: { color: '#5f6d66', fontSize: 11 },
      },
      {
        type: 'value',
        name: '成交(元)',
        nameTextStyle: { color: '#5f6d66', fontSize: 11 },
        splitLine: { show: false },
        axisLabel: { color: '#5f6d66', fontSize: 11 },
      },
    ],
    series: [
      {
        name: '订单数',
        type: 'bar',
        barMaxWidth: 24,
        itemStyle: {
          color: {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 0,
            y2: 1,
            colorStops: [
              { offset: 0, color: '#1f6f5c' },
              { offset: 1, color: '#4d9281' },
            ],
          },
          borderRadius: [6, 6, 0, 0],
        },
        data: days.map((day) => day.orders),
      },
      {
        name: '成交金额',
        type: 'line',
        yAxisIndex: 1,
        smooth: true,
        symbol: 'circle',
        symbolSize: 6,
        itemStyle: { color: '#c97a43' },
        lineStyle: { width: 2.5, color: '#c97a43' },
        areaStyle: {
          color: {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 0,
            y2: 1,
            colorStops: [
              { offset: 0, color: 'rgba(201, 122, 67, 0.22)' },
              { offset: 1, color: 'rgba(201, 122, 67, 0.02)' },
            ],
          },
        },
        data: days.map((day) => Number((day.revenueCents / 100).toFixed(2))),
      },
    ],
  }
})

const topProductsChartOption = computed<ECOption>(() => {
  const items = [...(trend.value?.topProducts ?? [])].reverse()
  return {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      backgroundColor: 'rgba(255, 255, 255, 0.96)',
      borderColor: '#e6ebe8',
      borderWidth: 1,
      padding: [10, 14],
      textStyle: { color: '#1c2a27', fontSize: 12 },
      extraCssText: 'border-radius: 12px; box-shadow: 0 14px 32px rgba(21, 77, 64, 0.12);',
      formatter(params) {
        const list = Array.isArray(params) ? params : [params]
        const idx = list[0]?.dataIndex ?? 0
        const item = items[idx]
        if (!item) return ''
        const shopSuffix = item.shopName ? ` (${item.shopName})` : ''
        return `${item.title}${shopSuffix}<br/>销量：${item.quantity} 件<br/>销售额：${formatPrice(item.revenueCents)}`
      },
    },
    grid: { left: 8, right: 20, top: 8, bottom: 16, containLabel: true },
    xAxis: {
      type: 'value',
      splitLine: { lineStyle: { color: '#e6ebe8', type: 'dashed' } },
      axisLabel: { color: '#5f6d66', fontSize: 11 },
    },
    yAxis: {
      type: 'category',
      data: items.map((item) =>
        item.title.length > 8 ? `${item.title.slice(0, 8)}…` : item.title,
      ),
      axisLine: { lineStyle: { color: '#e6ebe8' } },
      axisLabel: { color: '#1c2a27', fontSize: 11 },
    },
    series: [
      {
        name: '销售额',
        type: 'bar',
        barMaxWidth: 16,
        itemStyle: {
          color: {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 1,
            y2: 0,
            colorStops: [
              { offset: 0, color: '#7b938b' },
              { offset: 1, color: '#1f6f5c' },
            ],
          },
          borderRadius: [0, 6, 6, 0],
        },
        data: items.map((item) => Number((item.revenueCents / 100).toFixed(2))),
      },
    ],
  }
})

const action = ref('')
const dateRange = ref<[string, string] | null>(null)
const page = ref(1)
const total = ref(0)
const logs = ref<OperationLog[]>([])
const logsLoading = ref(false)
const exporting = ref(false)
const PAGE_SIZE = 20

const auditUsername = ref('')
const auditResult = ref<'' | 'true' | 'false'>('')
const auditRange = ref<[string, string] | null>(null)
const auditPage = ref(1)
const auditTotal = ref(0)
const audits = ref<LoginAudit[]>([])
const auditsLoading = ref(false)
const AUDIT_PAGE_SIZE = 10

const actionOptions = [
  { value: '', label: '全部治理动作' },
  { value: 'DISABLE_USER', label: '禁用账号' },
  { value: 'RESTORE_USER', label: '恢复账号' },
  { value: 'RESET_PASSWORD', label: '重置密码' },
  { value: 'CREATE_MERCHANT', label: '创建商家账号' },
  { value: 'CREATE_SHOP', label: '创建店铺' },
  { value: 'UPDATE_SHOP', label: '编辑店铺' },
  { value: 'DISABLE_SHOP', label: '停用店铺' },
  { value: 'ENABLE_SHOP', label: '启用店铺' },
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
  loadTrends()
  loadLogs()
  loadAudits()
})

watch(trendRange, () => {
  loadTrends()
})

watch([action, dateRange], () => {
  page.value = 1
  loadLogs()
})

watch([auditResult, auditRange], () => {
  auditPage.value = 1
  loadAudits()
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

async function loadTrends() {
  trendLoading.value = true
  try {
    trend.value = await fetchAdminTrends({
      from: trendRange.value?.[0],
      to: trendRange.value?.[1],
    })
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '经营趋势加载失败')
  } finally {
    trendLoading.value = false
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

async function loadAudits() {
  auditsLoading.value = true
  try {
    const result = await fetchLoginAudits({
      username: auditUsername.value.trim() || undefined,
      success: auditResult.value === '' ? undefined : auditResult.value === 'true',
      from: auditRange.value?.[0],
      to: auditRange.value?.[1],
      page: auditPage.value,
      size: AUDIT_PAGE_SIZE,
    })
    audits.value = result.items
    auditTotal.value = result.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '登录审计加载失败')
  } finally {
    auditsLoading.value = false
  }
}

function searchAudits() {
  auditPage.value = 1
  loadAudits()
}

function changeAuditPage(next: number) {
  auditPage.value = next
  loadAudits()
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
        <div class="stat-top">
          <span>消费者 / 商家</span>
          <span class="stat-icon green"><el-icon><UserFilled /></el-icon></span>
        </div>
        <strong class="tabular-nums">{{ overview.consumers }} / {{ overview.merchants }}</strong>
        <small class="tabular-nums">禁用账号 {{ overview.disabledUsers }}</small>
      </article>
      <article class="stat">
        <div class="stat-top">
          <span>商品状态</span>
          <span class="stat-icon sage"><el-icon><Goods /></el-icon></span>
        </div>
        <strong class="tabular-nums">{{ overview.productsOnSale }} 在售</strong>
        <small class="tabular-nums">下架 {{ overview.productsOffSale }} · 强制下架 {{ overview.productsForcedOff }}</small>
      </article>
      <article class="stat">
        <div class="stat-top">
          <span>订单与售后</span>
          <span class="stat-icon green"><el-icon><Tickets /></el-icon></span>
        </div>
        <strong class="tabular-nums">{{ overview.totalOrders }} / {{ overview.totalAfterSales }}</strong>
        <small class="tabular-nums">成交金额 {{ formatPrice(overview.revenueCents) }}</small>
      </article>
      <article class="stat">
        <div class="stat-top">
          <span>评价与举报</span>
          <span class="stat-icon amber"><el-icon><ChatDotRound /></el-icon></span>
        </div>
        <strong class="tabular-nums">{{ overview.totalReviews }} / {{ overview.pendingReports }}</strong>
        <small class="tabular-nums">已隐藏评价 {{ overview.hiddenReviews }} 条</small>
      </article>
    </section>

    <section class="panel" v-loading="trendLoading">
      <div class="panel-heading">
        <div>
          <p class="eyebrow">BUSINESS TREND</p>
          <h2>经营趋势</h2>
        </div>
        <div class="log-tools">
          <el-date-picker
            v-model="trendRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            :clearable="false"
            style="width: 250px"
          />
          <el-button text :loading="trendLoading" aria-label="刷新趋势" @click="loadTrends">
            <el-icon><Refresh /></el-icon>
          </el-button>
        </div>
      </div>

      <template v-if="trend">
        <div class="trend-summary">
          <div><span>订单</span><strong class="tabular-nums">{{ trend.totalOrders }}</strong></div>
          <div><span>成交金额</span><strong class="tabular-nums">{{ formatPrice(trend.revenueCents) }}</strong></div>
          <div><span>新增用户</span><strong class="tabular-nums">{{ trend.newUsers }}</strong></div>
          <div><span>售后单</span><strong class="tabular-nums">{{ trend.totalAfterSales }}</strong></div>
        </div>

        <div class="trend-grid">
          <div class="trend-chart-wrap">
            <EChartBox :option="trendChartOption" height="290px" />
          </div>

          <div class="top-products">
            <h3>热销商品 TOP5</h3>
            <el-empty v-if="trend.topProducts.length === 0" description="区间内暂无成交" :image-size="60" />
            <template v-else>
              <EChartBox :option="topProductsChartOption" height="170px" />
              <ol>
                <li v-for="item in trend.topProducts" :key="`${item.shopId}-${item.spuId}`">
                  <span>
                    {{ item.title }}
                    <small v-if="item.shopName"> · {{ item.shopName }}</small>
                  </span>
                  <em>{{ item.quantity }} 件 · {{ formatPrice(item.revenueCents) }}</em>
                </li>
              </ol>
            </template>
          </div>
        </div>
      </template>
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
          <el-button text :loading="logsLoading" aria-label="刷新日志" @click="loadLogs">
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

    <section class="panel" v-loading="auditsLoading">
      <div class="panel-heading">
        <div>
          <p class="eyebrow">LOGIN AUDIT</p>
          <h2>登录审计</h2>
        </div>
        <div class="log-tools">
          <el-input
            v-model="auditUsername"
            placeholder="搜索用户名"
            clearable
            style="width: 180px"
            @keyup.enter="searchAudits"
            @clear="searchAudits"
          />
          <el-select v-model="auditResult" style="width: 130px">
            <el-option label="全部结果" value="" />
            <el-option label="成功" value="true" />
            <el-option label="失败" value="false" />
          </el-select>
          <el-date-picker
            v-model="auditRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 250px"
          />
          <el-button plain @click="searchAudits">查询</el-button>
          <el-button text :loading="auditsLoading" aria-label="刷新登录审计" @click="loadAudits">
            <el-icon><Refresh /></el-icon>
          </el-button>
        </div>
      </div>

      <el-empty v-if="!auditsLoading && audits.length === 0" description="暂无登录记录" />
      <el-table v-else :data="audits" row-key="id" size="small">
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column prop="username" label="账号" min-width="140" />
        <el-table-column label="结果" width="90">
          <template #default="{ row }">
            <el-tag :type="row.success ? 'success' : 'danger'" size="small" effect="plain">
              {{ row.success ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="失败原因" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.failureReason || '—' }}</template>
        </el-table-column>
        <el-table-column prop="ip" label="IP" width="140" />
        <el-table-column label="User-Agent" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">{{ row.userAgent || '—' }}</template>
        </el-table-column>
      </el-table>

      <div v-if="auditTotal > AUDIT_PAGE_SIZE" class="pagination">
        <el-pagination
          background
          layout="prev, pager, next"
          :page-size="AUDIT_PAGE_SIZE"
          :total="auditTotal"
          :current-page="auditPage"
          @current-change="changeAuditPage"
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

.stat span {
  font-size: 12px;
  color: var(--muted);
}

.stat strong {
  font-size: 24px;
  letter-spacing: -0.02em;
}

.stat small {
  font-size: 12px;
  color: var(--muted);
}

.trend-summary {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 16px;
}

.trend-summary div {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 13px 14px;
  background: #f8faf9;
  border: 1px solid #e4eae6;
  border-radius: 12px;
}

.trend-summary span {
  font-size: 12px;
  color: var(--muted);
}

.trend-summary strong {
  font-size: 22px;
  letter-spacing: -0.02em;
}

.trend-grid {
  display: grid;
  grid-template-columns: 1.65fr 1fr;
  gap: 18px;
  align-items: start;
}

.trend-chart-wrap {
  min-width: 0;
  padding: 6px 4px 0;
}

.top-products h3 {
  margin: 0 0 10px;
  font-size: 14px;
}

.top-products ol {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin: 0;
  padding-left: 18px;
  font-size: 12px;
}

.top-products li {
  display: flex;
  justify-content: space-between;
  gap: 8px;
}

.top-products em {
  font-style: normal;
  color: var(--muted);
  white-space: nowrap;
}

.distribution-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.panel {
  padding: 22px;
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-xs);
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

  .distribution-grid,
  .trend-grid {
    grid-template-columns: 1fr;
  }

  .trend-summary {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .page-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .stat-grid,
  .trend-summary {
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
