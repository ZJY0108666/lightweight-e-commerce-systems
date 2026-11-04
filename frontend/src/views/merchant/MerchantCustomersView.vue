<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Bell, Refresh, UserFilled } from '@element-plus/icons-vue'
import { fetchCustomerSegments, remindCustomers } from '../../api/customer'
import type { CustomerSegment, CustomerSegmentItem, CustomerSegmentList } from '../../types'
import { formatDateTime, formatPrice } from '../../utils/format'

const data = ref<CustomerSegmentList | null>(null)
const loading = ref(false)
const activeSegment = ref<CustomerSegment | 'ALL'>('ALL')
const selected = ref<CustomerSegmentItem[]>([])
const reminding = ref(false)
const customerTable = ref<{ clearSelection: () => void } | null>(null)

const tabs: Array<{ value: CustomerSegment | 'ALL'; label: string }> = [
  { value: 'ALL', label: '全部顾客' },
  { value: 'NEW', label: '新客' },
  { value: 'REGULAR', label: '常客' },
  { value: 'DORMANT', label: '沉睡客' },
  { value: 'VIP', label: '高价值' },
]

const filtered = computed(() => {
  if (!data.value) return []
  if (activeSegment.value === 'ALL') return data.value.customers
  return data.value.customers.filter((customer) => customer.segment === activeSegment.value)
})

function tabCount(value: CustomerSegment | 'ALL'): number {
  if (!data.value) return 0
  return value === 'ALL'
    ? data.value.customers.length
    : data.value.counts[value] ?? 0
}

function segmentTagType(segment: CustomerSegment): 'success' | 'warning' | 'danger' | 'info' {
  switch (segment) {
    case 'VIP':
      return 'warning'
    case 'REGULAR':
      return 'success'
    case 'DORMANT':
      return 'danger'
    default:
      return 'info'
  }
}

onMounted(load)

async function load() {
  loading.value = true
  try {
    data.value = await fetchCustomerSegments()
    selected.value = []
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '顾客数据加载失败')
  } finally {
    loading.value = false
  }
}

function onSelectionChange(rows: CustomerSegmentItem[]) {
  selected.value = rows
}

async function remindSelected() {
  if (!selected.value.length) {
    ElMessage.warning('请先选择顾客')
    return
  }
  reminding.value = true
  try {
    const targets = selected.value.slice(0, 50)
    if (selected.value.length > 50) {
      ElMessage.warning('一次最多提醒 50 位顾客，本次发送前 50 位')
    }
    const sent = await remindCustomers(targets.map((customer) => customer.userId))
    ElMessage.success(`已向 ${sent} 位顾客发送今日菜单提醒`)
    selected.value = []
    customerTable.value?.clearSelection()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '发送提醒失败')
  } finally {
    reminding.value = false
  }
}

async function remindDormant() {
  const dormant = (data.value?.customers ?? []).filter((customer) => customer.segment === 'DORMANT')
  if (!dormant.length) {
    ElMessage.info('当前没有沉睡顾客')
    return
  }
  selected.value = dormant.slice(0, 50)
  await remindSelected()
}
</script>

<template>
  <div class="customers-page" v-loading="loading">
    <header class="page-heading">
      <div>
        <p class="eyebrow">CUSTOMER CARE</p>
        <h1>顾客运营</h1>
        <p class="heading-sub">
          按订单自动分层：新客、常客、沉睡客、高价值；一键发送站内菜单提醒，不群发优惠券。
        </p>
      </div>
      <div class="heading-actions">
        <el-button plain :loading="reminding" @click="remindDormant">
          <el-icon><Bell /></el-icon>
          唤醒沉睡客
        </el-button>
        <el-button type="primary" :disabled="!selected.length" :loading="reminding" @click="remindSelected">
          <el-icon><Bell /></el-icon>
          提醒选中 ({{ selected.length }})
        </el-button>
        <el-button text :loading="loading" @click="load">
          <el-icon><Refresh /></el-icon>
        </el-button>
      </div>
    </header>

    <div class="segment-tabs">
      <button
        v-for="tab in tabs"
        :key="tab.value"
        type="button"
        class="segment-chip"
        :class="{ active: activeSegment === tab.value }"
        @click="activeSegment = tab.value"
      >
        {{ tab.label }}
        <span>{{ tabCount(tab.value) }}</span>
      </button>
    </div>

    <section class="panel">
      <div class="panel-heading">
        <div>
          <p class="eyebrow">CUSTOMERS</p>
          <h2>顾客名单</h2>
        </div>
        <span class="count-note">按最近下单时间排序</span>
      </div>

      <el-empty v-if="!loading && filtered.length === 0" description="当前分层没有顾客">
        <template #image><el-icon :size="48"><UserFilled /></el-icon></template>
      </el-empty>
      <el-table
        v-else
        ref="customerTable"
        :data="filtered"
        row-key="userId"
        size="small"
        @selection-change="onSelectionChange"
      >
        <el-table-column type="selection" width="44" />
        <el-table-column prop="nickname" label="顾客" min-width="120" />
        <el-table-column prop="phone" label="手机号" width="130" />
        <el-table-column label="分层" width="100">
          <template #default="{ row }">
            <el-tag :type="segmentTagType(row.segment)" size="small" effect="plain">
              {{ row.segmentLabel }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="orderCount" label="订单" width="80" />
        <el-table-column label="累计消费" width="110">
          <template #default="{ row }">{{ formatPrice(row.totalSpentCents) }}</template>
        </el-table-column>
        <el-table-column label="最近下单" width="170">
          <template #default="{ row }">{{ formatDateTime(row.lastOrderAt) }}</template>
        </el-table-column>
        <el-table-column label="距今天数" width="100">
          <template #default="{ row }">{{ row.daysSinceLastOrder }} 天</template>
        </el-table-column>
      </el-table>
    </section>
  </div>
</template>

<style scoped>
.customers-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.page-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  flex-wrap: wrap;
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
  max-width: 720px;
  margin: 12px 0 0;
  font-size: 13px;
  color: var(--muted);
}

.heading-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.segment-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding: 14px 0;
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}

.segment-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 14px;
  font: inherit;
  font-size: 12px;
  color: var(--muted);
  background: transparent;
  border: 1px solid var(--line);
  border-radius: 999px;
  cursor: pointer;
}

.segment-chip span {
  padding: 1px 6px;
  font-size: 10px;
  background: #f2efe7;
  border-radius: 999px;
}

.segment-chip:hover,
.segment-chip.active {
  color: #f6f1e6;
  background: var(--brand);
  border-color: var(--brand);
}

.segment-chip.active span {
  color: var(--brand);
  background: #f6f1e6;
}

.panel {
  padding: 20px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--line);
  border-radius: 16px;
}

.panel-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 12px;
}

.panel-heading h2 {
  margin: 0;
  font-size: 20px;
}

.count-note {
  font-size: 11px;
  color: var(--muted);
}
</style>
