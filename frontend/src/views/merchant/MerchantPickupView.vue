<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Stamp } from '@element-plus/icons-vue'
import {
  checkInPickupByCode,
  fetchMerchantPickups,
  updatePickupSlots,
} from '../../api/pickup'
import type { MerchantPickup, MerchantPickupList } from '../../types'
import { formatDateTime } from '../../utils/format'

function isoDate(date: Date): string {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

const today = isoDate(new Date())
const tomorrow = (() => {
  const date = new Date()
  date.setDate(date.getDate() + 1)
  return isoDate(date)
})()

const selectedDate = ref(today)
const data = ref<MerchantPickupList | null>(null)
const loading = ref(false)
const checking = ref(false)
const savingSlots = ref(false)
const codeInput = ref('')
const slotCapacities = ref<Record<string, number>>({})

const pickups = computed(() => data.value?.pickups ?? [])
const slots = computed(() => data.value?.slots ?? [])
const pendingPortions = computed(() => {
  if (!data.value) return 0
  return Math.max(0, data.value.totalPortions - data.value.pickedPortions)
})

function disabledDate(date: Date): boolean {
  const start = new Date()
  start.setHours(0, 0, 0, 0)
  const end = new Date(start)
  end.setDate(end.getDate() + 7)
  return date < start || date > end
}

async function load() {
  loading.value = true
  try {
    const result = await fetchMerchantPickups(selectedDate.value)
    data.value = result
    const capacities: Record<string, number> = {}
    for (const slot of result.slots) {
      capacities[slot.slot] = slot.capacity
    }
    slotCapacities.value = capacities
  } catch (error) {
    data.value = null
    ElMessage.error(error instanceof Error ? error.message : '取餐数据加载失败')
  } finally {
    loading.value = false
  }
}

async function checkInByCode() {
  const code = codeInput.value.trim()
  if (!/^\d{6}$/.test(code)) {
    ElMessage.warning('请输入 6 位取餐码')
    return
  }
  checking.value = true
  try {
    await checkInPickupByCode(code, selectedDate.value)
    ElMessage.success('已核销，可以取餐')
    codeInput.value = ''
    await load()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '核销失败')
  } finally {
    checking.value = false
  }
}

async function checkIn(pickup: MerchantPickup) {
  checking.value = true
  try {
    await checkInPickupByCode(pickup.code, selectedDate.value)
    ElMessage.success('已核销')
    await load()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '核销失败')
  } finally {
    checking.value = false
  }
}

async function saveSlots() {
  if (!data.value) return
  savingSlots.value = true
  try {
    const payload = data.value.slots.map((slot) => ({
      ...slot,
      capacity: slotCapacities.value[slot.slot] ?? slot.capacity,
    }))
    data.value = await updatePickupSlots(payload, selectedDate.value)
    ElMessage.success('时段容量已保存')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '容量保存失败')
  } finally {
    savingSlots.value = false
  }
}

onMounted(load)
watch(selectedDate, load)
</script>

<template>
  <div class="pickup-page" v-loading="loading">
    <header class="page-heading">
      <div>
        <p class="eyebrow">PICKUP DESK</p>
        <h1>取餐核销</h1>
        <p class="heading-sub">
          顾客报 6 位取餐码，店员核销后标记已取餐；同一码不能重复核销。
        </p>
      </div>
      <div class="heading-actions">
        <el-date-picker
          v-model="selectedDate"
          type="date"
          value-format="YYYY-MM-DD"
          :clearable="false"
          :disabled-date="disabledDate"
          style="width: 150px"
        />
        <el-button-group>
          <el-button :type="selectedDate === today ? 'primary' : ''" @click="selectedDate = today">
            今天
          </el-button>
          <el-button :type="selectedDate === tomorrow ? 'primary' : ''" @click="selectedDate = tomorrow">
            明天
          </el-button>
        </el-button-group>
        <el-button text :loading="loading" aria-label="刷新" @click="load">
          <el-icon><Refresh /></el-icon>
        </el-button>
      </div>
    </header>

    <section class="panel checkin-panel">
      <div class="checkin-copy">
        <p class="eyebrow">SCAN OR TYPE</p>
        <h2>输入取餐码</h2>
        <p>顾客到店出示取餐码，输入后立即核销。</p>
      </div>
      <div class="checkin-form">
        <el-input
          v-model="codeInput"
          size="large"
          maxlength="6"
          inputmode="numeric"
          placeholder="6 位取餐码"
          class="code-input"
          @keyup.enter="checkInByCode"
        />
        <el-button type="primary" size="large" :loading="checking" @click="checkInByCode">
          <el-icon><Stamp /></el-icon>
          核销
        </el-button>
      </div>
    </section>

    <section class="stat-grid">
      <article class="stat-card primary">
        <span>待取</span>
        <strong>{{ data?.pendingPickups ?? 0 }}</strong>
        <small>笔 · 共 {{ pendingPortions }} 份</small>
      </article>
      <article class="stat-card">
        <span>已核销</span>
        <strong>{{ data?.pickedPortions ?? 0 }}</strong>
        <small>份 · {{ data?.pickedPickups ?? 0 }} 笔</small>
      </article>
      <article class="stat-card">
        <span>当日合计</span>
        <strong>{{ data?.totalPortions ?? 0 }}</strong>
        <small>份 · {{ data?.totalPickups ?? 0 }} 笔</small>
      </article>
    </section>

    <section class="panel slots-panel">
      <header class="panel-head">
        <div>
          <p class="eyebrow">SLOT CAPACITY</p>
          <h2>时段容量</h2>
        </div>
        <span class="panel-note">容量按星期生效 · 默认 20 份</span>
      </header>
      <div class="slot-list">
        <div v-for="slot in slots" :key="slot.slot" class="slot-row">
          <strong>{{ slot.slot }}</strong>
          <label class="slot-capacity">
            <span>容量</span>
            <el-input-number
              v-model="slotCapacities[slot.slot]"
              :min="1"
              :max="500"
              size="small"
              controls-position="right"
            />
          </label>
          <span>已预约 {{ slot.booked }}</span>
          <span :class="{ full: slot.remaining === 0 }">剩余 {{ slot.remaining }}</span>
        </div>
      </div>
      <el-button type="primary" plain :loading="savingSlots" @click="saveSlots">
        保存容量
      </el-button>
    </section>

    <section class="panel">
      <header class="panel-head">
        <div>
          <p class="eyebrow">PICKUPS</p>
          <h2>取餐清单</h2>
        </div>
        <span class="panel-note">{{ pickups.length }} 笔</span>
      </header>

      <div v-if="pickups.length > 0" class="table-wrap">
        <table class="pickup-table">
          <thead>
            <tr>
              <th>取餐码</th>
              <th>时段</th>
              <th>商品</th>
              <th>顾客</th>
              <th class="num">份数</th>
              <th>状态</th>
              <th class="action-col">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="pickup in pickups" :key="pickup.id" :class="{ done: pickup.status === 'PICKED_UP' }">
              <td>
                <span class="code">{{ pickup.code }}</span>
              </td>
              <td data-label="时段">{{ pickup.pickupSlot }}</td>
              <td data-label="商品">
                <strong>{{ pickup.spuTitle }}</strong>
                <small class="source-tag">{{ pickup.sourceLabel }}</small>
              </td>
              <td data-label="顾客">
                <div class="customer">
                  <strong>{{ pickup.userNickname }}</strong>
                  <span>{{ pickup.userPhone || '—' }}</span>
                </div>
              </td>
              <td class="num" data-label="份数">{{ pickup.quantity }}</td>
              <td data-label="状态">
                <span class="state" :class="{ done: pickup.status === 'PICKED_UP' }">
                  {{ pickup.statusLabel }}
                </span>
                <small v-if="pickup.pickedUpAt" class="picked-at">
                  {{ pickup.pickedUpByName }} · {{ formatDateTime(pickup.pickedUpAt) }}
                </small>
              </td>
              <td class="action-col" data-label="操作">
                <el-button
                  v-if="pickup.status === 'READY'"
                  type="primary"
                  plain
                  size="small"
                  :loading="checking"
                  @click="checkIn(pickup)"
                >
                  核销
                </el-button>
                <span v-else class="muted">已核销</span>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <div v-else class="empty-state">
        <el-icon :size="26"><Stamp /></el-icon>
        <strong>这个日期没有订阅取餐</strong>
        <p>有订阅生效后，这里会自动生成取餐码。</p>
      </div>
    </section>
  </div>
</template>

<style scoped>
.pickup-page {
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

.eyebrow {
  margin: 0 0 8px;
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
  max-width: 620px;
  margin: 10px 0 0;
  font-size: 13px;
  line-height: 1.8;
  color: var(--muted);
}

.heading-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.panel {
  padding: 20px 22px 18px;
  background: rgba(255, 255, 255, 0.82);
  border: 1px solid var(--line);
  border-radius: 18px;
  box-shadow: 0 12px 30px rgba(31, 55, 47, 0.04);
}

.checkin-panel {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  flex-wrap: wrap;
  background:
    radial-gradient(circle at 92% 8%, rgba(232, 178, 122, 0.16), transparent 34%),
    linear-gradient(135deg, #edf3ec, #f8f3e7 70%);
  border-color: #cfe2dc;
}

.checkin-copy h2 {
  margin: 0;
  font-size: 24px;
  letter-spacing: -0.02em;
}

.checkin-copy p:not(.eyebrow) {
  margin: 6px 0 0;
  font-size: 12px;
  color: var(--muted);
}

.checkin-form {
  display: flex;
  align-items: center;
  gap: 10px;
}

.code-input {
  width: 240px;
}

.checkin-form :deep(.el-input__wrapper) {
  height: 50px;
  background: #fffdf8;
  border-radius: 12px;
}

.checkin-form :deep(.el-input__inner) {
  font-family: var(--mono);
  font-size: 20px;
  letter-spacing: 0.2em;
}

.checkin-form :deep(.el-button) {
  height: 50px;
  padding: 0 22px;
  border-radius: 12px;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.stat-card {
  display: grid;
  gap: 5px;
  padding: 18px 20px;
  background: rgba(255, 255, 255, 0.78);
  border: 1px solid var(--line);
  border-radius: 16px;
}

.stat-card > span {
  font-size: 12px;
  color: var(--muted);
}

.stat-card strong {
  font-family: var(--mono);
  font-size: 30px;
  line-height: 1.1;
  color: var(--ink);
  font-variant-numeric: tabular-nums;
}

.stat-card small {
  font-size: 11px;
  color: #8a968f;
}

.stat-card.primary {
  color: #f6f1e6;
  background: linear-gradient(150deg, #1b5748, #144537);
  border-color: #144537;
}

.stat-card.primary > span,
.stat-card.primary small {
  color: rgba(246, 241, 230, 0.72);
}

.stat-card.primary strong {
  color: #f6f1e6;
}

.panel-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
}

.panel-head h2 {
  margin: 0;
  font-size: 22px;
  letter-spacing: -0.02em;
}

.panel-note {
  font-size: 12px;
  color: var(--muted);
  white-space: nowrap;
}

.slot-list {
  display: grid;
  gap: 8px;
  margin-bottom: 12px;
}

.slot-row {
  display: grid;
  grid-template-columns: minmax(120px, 1.2fr) minmax(160px, 1fr) auto auto;
  gap: 16px;
  align-items: center;
  padding: 10px 12px;
  font-size: 12px;
  color: var(--muted);
  background: #fbf9f2;
  border: 1px solid #eee8da;
  border-radius: 10px;
}

.slot-row strong {
  color: var(--ink);
  font-family: var(--mono);
  font-size: 13px;
}

.slot-row .full {
  color: #a44934;
  font-weight: 600;
}

.slot-capacity {
  display: flex;
  align-items: center;
  gap: 8px;
}

.slot-capacity :deep(.el-input-number) {
  width: 110px;
}

.table-wrap {
  overflow-x: auto;
}

table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

th {
  padding: 9px 10px;
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.06em;
  text-align: left;
  color: var(--muted);
  border-bottom: 1px solid var(--line);
  white-space: nowrap;
}

td {
  padding: 11px 10px;
  border-bottom: 1px solid #eee8da;
  vertical-align: middle;
}

tbody tr:last-child td {
  border-bottom: 0;
}

tbody tr.done {
  opacity: 0.68;
}

.num {
  text-align: right;
  font-family: var(--mono);
  font-variant-numeric: tabular-nums;
}

.code {
  font-family: var(--mono);
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 0.16em;
  color: var(--brand);
  white-space: nowrap;
}

.customer {
  display: grid;
  gap: 2px;
}

.customer strong {
  font-size: 12px;
  font-weight: 600;
}

.customer span {
  font-size: 10px;
  color: var(--muted);
}

.source-tag {
  display: inline-block;
  margin-left: 6px;
  padding: 1px 6px;
  font-size: 9px;
  color: #7d8a83;
  background: #f1f0ea;
  border: 1px solid #e3ded1;
  border-radius: 999px;
  vertical-align: middle;
}

.state {
  display: inline-block;
  padding: 3px 8px;
  font-size: 10px;
  color: #96631c;
  background: #fdf6e7;
  border: 1px solid #efd9a7;
  border-radius: 999px;
  white-space: nowrap;
}

.state.done {
  color: var(--brand);
  background: #eef6f2;
  border-color: #cfe2dc;
}

.picked-at {
  display: block;
  margin-top: 3px;
  font-size: 9px;
  color: #9a9587;
}

.action-col {
  width: 90px;
  text-align: right;
}

.muted {
  font-size: 11px;
  color: #9a9587;
}

.empty-state {
  display: grid;
  justify-items: center;
  gap: 7px;
  padding: 40px 16px;
  text-align: center;
  color: var(--muted);
}

.empty-state .el-icon {
  color: var(--brand);
  opacity: 0.7;
}

.empty-state strong {
  font-size: 14px;
  color: var(--ink);
}

.empty-state p {
  margin: 0;
  font-size: 12px;
}

@media (max-width: 900px) {
  .stat-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .slot-row {
    grid-template-columns: minmax(100px, 1fr) minmax(140px, 1fr) auto;
  }

  .slot-row > :last-child {
    grid-column: 2 / -1;
    justify-self: end;
  }
}

@media (max-width: 640px) {
  .page-heading {
    align-items: flex-start;
  }

  .heading-actions {
    width: 100%;
  }

  .panel {
    padding: 16px 14px;
  }

  .checkin-panel {
    align-items: flex-start;
    flex-direction: column;
  }

  .checkin-form {
    width: 100%;
  }

  .code-input {
    flex: 1;
    width: auto;
  }

  .stat-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .stat-card {
    padding: 12px;
  }

  .stat-card strong {
    font-size: 22px;
  }

  .stat-card small {
    font-size: 10px;
  }

  .slot-row {
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
    gap: 8px;
  }

  .slot-row > :last-child {
    grid-column: 1 / -1;
    justify-self: start;
  }
}

@media (max-width: 720px) {
  .pickup-table thead {
    display: none;
  }

  .pickup-table,
  .pickup-table tbody,
  .pickup-table tr,
  .pickup-table td {
    display: block;
    width: 100%;
  }

  .pickup-table {
    min-width: 0;
  }

  .pickup-table tr {
    padding: 8px 0 10px;
    border-bottom: 1px solid #eee8da;
  }

  .pickup-table tr:last-child {
    border-bottom: 0;
  }

  .pickup-table td {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    padding: 3px 0;
    border: 0;
  }

  .pickup-table td::before {
    content: attr(data-label);
    flex: 0 0 auto;
    font-size: 11px;
    color: var(--muted);
  }

  .pickup-table td:first-child {
    padding-bottom: 6px;
  }

  .pickup-table td:first-child::before {
    content: none;
  }

  .pickup-table .action-col {
    width: auto;
    text-align: right;
  }

  .pickup-table .customer {
    text-align: right;
  }
}
</style>
