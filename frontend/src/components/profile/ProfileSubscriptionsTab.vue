<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fetchMyPickups } from '../../api/pickup'
import {
  cancelSubscription,
  fetchMySubscriptions,
  pauseSubscription,
  resumeSubscription,
} from '../../api/subscription'
import { useAuthStore } from '../../stores/auth'
import type { Pickup, Subscription } from '../../types'
import { formatDateTime, formatPrice } from '../../utils/format'
import { weekdayLabels } from '../../utils/weekday'

const props = defineProps<{
  active: boolean
}>()

const auth = useAuthStore()
const router = useRouter()

function isoDate(date: Date): string {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function disabledPickupDate(time: Date): boolean {
  const start = new Date()
  start.setHours(0, 0, 0, 0)
  const end = new Date(start)
  end.setDate(end.getDate() + 7)
  return time < start || time > end
}

const subscriptions = ref<Subscription[]>([])
const subscriptionsLoading = ref(false)
const pickupDate = ref(isoDate(new Date()))
const pickups = ref<Pickup[]>([])
const pickupsLoading = ref(false)

function updatePickupDate(offset: number) {
  const date = new Date()
  date.setDate(date.getDate() + offset)
  pickupDate.value = isoDate(date)
}

async function loadSubscriptions() {
  subscriptionsLoading.value = true
  try {
    subscriptions.value = await fetchMySubscriptions()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '订阅加载失败')
  } finally {
    subscriptionsLoading.value = false
  }
}

async function loadPickups() {
  if (!auth.user) {
    pickups.value = []
    return
  }
  pickupsLoading.value = true
  try {
    pickups.value = await fetchMyPickups(pickupDate.value)
  } catch {
    pickups.value = []
  } finally {
    pickupsLoading.value = false
  }
}

watch(pickupDate, () => {
  if (props.active) {
    loadPickups()
  }
})

watch(
  () => props.active,
  (isActive) => {
    if (isActive) {
      loadSubscriptions()
      loadPickups()
    }
  },
  { immediate: true },
)

async function toggleSubscription(subscription: Subscription) {
  try {
    if (subscription.status === 'ACTIVE') {
      await pauseSubscription(subscription.id)
      ElMessage.success('订阅已暂停')
    } else if (subscription.status === 'PAUSED') {
      await resumeSubscription(subscription.id)
      ElMessage.success('订阅已恢复')
    }
    await loadSubscriptions()
    await loadPickups()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '操作失败')
  }
}

async function stopSubscription(subscription: Subscription) {
  try {
    await ElMessageBox.confirm('取消后订阅不可恢复，确定取消吗？', '取消订阅', {
      type: 'warning',
      confirmButtonText: '取消订阅',
      cancelButtonText: '保留',
    })
    await cancelSubscription(subscription.id)
    ElMessage.success('订阅已取消')
    await loadSubscriptions()
    await loadPickups()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error instanceof Error ? error.message : '取消失败')
    }
  }
}
</script>

<template>
  <section class="panel" v-loading="subscriptionsLoading">
    <div class="panel-heading">
      <div>
        <p class="eyebrow">MEAL SUBSCRIPTIONS</p>
        <h2>我的订阅</h2>
      </div>
      <span class="count-note">{{ subscriptions.length }} 个</span>
    </div>

    <section class="pickup-box" v-loading="pickupsLoading">
      <div class="pickup-head">
        <div>
          <p class="eyebrow">PICKUP CODE</p>
          <h3>取餐码</h3>
        </div>
        <div class="pickup-date">
          <button type="button" class="pickup-day" @click="updatePickupDate(0)">今天</button>
          <button type="button" class="pickup-day" @click="updatePickupDate(1)">明天</button>
          <el-date-picker
            v-model="pickupDate"
            type="date"
            value-format="YYYY-MM-DD"
            :clearable="false"
            :disabled-date="disabledPickupDate"
            size="small"
            style="width: 140px"
          />
        </div>
      </div>
      <p class="pickup-hint">到店把 6 位取餐码报给店员核销；只显示当天生效的订阅。</p>

      <div v-if="pickups.length" class="pickup-items">
        <article
          v-for="pickup in pickups"
          :key="pickup.id"
          class="pickup-item"
          :class="{ done: pickup.status === 'PICKED_UP' }"
        >
          <div class="pickup-code">{{ pickup.code }}</div>
          <div class="pickup-info">
            <strong>{{ pickup.spuTitle }} × {{ pickup.quantity }}</strong>
            <span>
              {{ pickup.shopName || '店铺' }} · {{ pickup.pickupSlot }} · {{ pickup.sourceLabel }}
            </span>
          </div>
          <span class="pickup-state" :class="{ done: pickup.status === 'PICKED_UP' }">
            {{ pickup.statusLabel }}
          </span>
        </article>
      </div>
      <p v-else class="pickup-empty">这天没有订阅取餐。</p>
    </section>

    <el-empty v-if="!subscriptionsLoading && subscriptions.length === 0" description="还没有午餐订阅">
      <el-button type="primary" plain @click="router.push('/shops')">去店铺订阅</el-button>
    </el-empty>

    <div v-else class="subscription-list">
      <article v-for="item in subscriptions" :key="item.id" class="subscription-card">
        <div class="subscription-head">
          <div>
            <strong>{{ item.spuTitle }}</strong>
            <span>每周 {{ weekdayLabels(item.weekdays) }} · {{ item.pickupSlot }} 自提</span>
          </div>
          <el-tag
            :type="item.status === 'ACTIVE' ? 'success' : item.status === 'PAUSED' ? 'warning' : 'info'"
            effect="plain"
          >
            {{ item.statusLabel }}
          </el-tag>
        </div>
        <div class="subscription-meta">
          <span>店铺 {{ item.shopName || `#${item.shopId}` }}</span>
          <span>开始日期 {{ item.startDate }}</span>
          <span>每餐 {{ item.quantity }} 份</span>
          <span>单份 {{ formatPrice(item.unitPriceCents) }}</span>
          <span>每周预估 {{ formatPrice(item.weeklyPriceCents) }}</span>
          <span>创建于 {{ formatDateTime(item.createdAt) }}</span>
        </div>
        <div class="subscription-actions">
          <el-button
            v-if="item.status !== 'CANCELLED'"
            text
            size="small"
            @click="toggleSubscription(item)"
          >
            {{ item.status === 'ACTIVE' ? '暂停' : '恢复' }}
          </el-button>
          <el-button
            v-if="item.status !== 'CANCELLED'"
            text
            size="small"
            type="danger"
            @click="stopSubscription(item)"
          >
            取消订阅
          </el-button>
        </div>
      </article>
    </div>
  </section>
</template>

<style scoped>
.panel {
  padding: 26px;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.eyebrow {
  margin: 0 0 9px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.panel-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 20px;
}

.panel-heading h2 {
  margin: 0;
  font-size: 20px;
}

.count-note {
  font-size: 12px;
  color: var(--muted);
}

.pickup-box {
  margin-bottom: 18px;
  padding: 16px;
  background: #f1f6f2;
  border: 1px solid #cfe2dc;
  border-radius: 14px;
}

.pickup-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.pickup-head h3 {
  margin: 0;
  font-size: 18px;
}

.pickup-date {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.pickup-day {
  padding: 4px 9px;
  font: inherit;
  font-size: 11px;
  color: var(--brand);
  background: #fffdf8;
  border: 1px solid #cfe2dc;
  border-radius: 999px;
  cursor: pointer;
}

.pickup-hint {
  margin: 8px 0 0;
  font-size: 11px;
  color: #7d8a83;
}

.pickup-items {
  display: grid;
  gap: 8px;
  margin-top: 12px;
}

.pickup-item {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 12px 14px;
  background: #fffdf8;
  border: 1px solid #dbe8e1;
  border-radius: 12px;
}

.pickup-item.done {
  opacity: 0.72;
}

.pickup-code {
  font-family: var(--mono);
  font-size: 26px;
  font-weight: 700;
  letter-spacing: 0.16em;
  color: var(--brand);
  font-variant-numeric: tabular-nums;
}

.pickup-info {
  display: grid;
  flex: 1;
  gap: 3px;
}

.pickup-info strong {
  font-size: 13px;
}

.pickup-info span {
  font-size: 11px;
  color: var(--muted);
}

.pickup-state {
  padding: 3px 8px;
  font-size: 10px;
  color: #96631c;
  background: #fdf6e7;
  border: 1px solid #efd9a7;
  border-radius: 999px;
  white-space: nowrap;
}

.pickup-state.done {
  color: var(--brand);
  background: #eef6f2;
  border-color: #cfe2dc;
}

.pickup-empty {
  margin: 10px 0 0;
  font-size: 12px;
  color: var(--muted);
}

.subscription-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.subscription-card {
  padding: 14px 16px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 12px;
}

.subscription-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.subscription-head div {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.subscription-head strong {
  font-size: 14px;
}

.subscription-head span,
.subscription-meta span {
  font-size: 11px;
  color: var(--muted);
}

.subscription-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  margin-top: 8px;
}

.subscription-actions {
  display: flex;
  justify-content: flex-end;
  gap: 2px;
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px solid var(--line);
}

@media (max-width: 560px) {
  .pickup-item {
    align-items: flex-start;
    flex-wrap: wrap;
    gap: 8px;
  }

  .pickup-code {
    font-size: 22px;
  }

  .pickup-state {
    margin-left: auto;
  }
}
</style>
