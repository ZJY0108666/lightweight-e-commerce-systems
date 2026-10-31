<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Calendar, Refresh } from '@element-plus/icons-vue'
import { fetchMerchantSubscriptions } from '../../api/subscription'
import type { MerchantSubscriptionList } from '../../types'
import { weekdayLabels } from '../../utils/weekday'

function isoDate(date: Date): string {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

const selectedDate = ref(isoDate(new Date()))
const data = ref<MerchantSubscriptionList | null>(null)
const loading = ref(false)

const slotGroups = computed(() => {
  if (!data.value) return []
  const groups = new Map<string, { slot: string; portions: number; items: Map<string, number> }>()
  for (const subscription of data.value.subscriptions) {
    const group = groups.get(subscription.pickupSlot) ?? {
      slot: subscription.pickupSlot,
      portions: 0,
      items: new Map<string, number>(),
    }
    group.portions += subscription.quantity
    group.items.set(subscription.spuTitle,
      (group.items.get(subscription.spuTitle) ?? 0) + subscription.quantity)
    groups.set(subscription.pickupSlot, group)
  }
  return [...groups.values()]
    .sort((a, b) => a.slot.localeCompare(b.slot))
    .map((group) => ({
      ...group,
      items: [...group.items.entries()].map(([title, quantity]) => ({ title, quantity })),
    }))
})

onMounted(load)
watch(selectedDate, load)

async function load() {
  loading.value = true
  try {
    data.value = await fetchMerchantSubscriptions(selectedDate.value)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '订阅备餐加载失败')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="subscription-page" v-loading="loading">
    <header class="page-heading">
      <div>
        <p class="eyebrow">MEAL SUBSCRIPTIONS</p>
        <h1>订阅备餐</h1>
        <p class="heading-sub">
          预约制订阅按取餐日汇总；到店自提、线下结算。可按日期查看备餐量。
        </p>
      </div>
      <div class="heading-actions">
        <el-date-picker
          v-model="selectedDate"
          type="date"
          value-format="YYYY-MM-DD"
          :clearable="false"
          style="width: 150px"
        />
        <el-button text :loading="loading" aria-label="刷新" @click="load">
          <el-icon><Refresh /></el-icon>
        </el-button>
      </div>
    </header>

    <section class="summary-card">
      <div>
        <span><el-icon><Calendar /></el-icon> {{ selectedDate }} 备餐总量</span>
        <strong>{{ data?.totalPortions ?? 0 }}<small> 份</small></strong>
      </div>
      <div class="summary-note">
        {{ data?.subscriptions.length ?? 0 }} 个生效订阅
      </div>
    </section>

    <section v-if="slotGroups.length" class="slot-grid">
      <article v-for="group in slotGroups" :key="group.slot" class="slot-card">
        <div class="slot-head">
          <strong>{{ group.slot }}</strong>
          <span>{{ group.portions }} 份</span>
        </div>
        <div class="slot-items">
          <div v-for="item in group.items" :key="item.title">
            <span>{{ item.title }}</span>
            <strong>{{ item.quantity }}</strong>
          </div>
        </div>
      </article>
    </section>

    <section class="panel">
      <div class="panel-heading">
        <div>
          <p class="eyebrow">SUBSCRIBERS</p>
          <h2>取餐名单</h2>
        </div>
        <span class="count-note">按自提时段与商品排序</span>
      </div>

      <el-empty v-if="!loading && !data?.subscriptions.length" description="当天没有订阅">
        在消费者端「今日菜单 → 订阅午餐」即可产生预约。
      </el-empty>
      <el-table v-else :data="data?.subscriptions ?? []" row-key="id" size="small">
        <el-table-column prop="userNickname" label="顾客" width="120" />
        <el-table-column prop="userPhone" label="手机号" width="130" />
        <el-table-column prop="spuTitle" label="午餐" min-width="180" />
        <el-table-column prop="pickupSlot" label="自提时段" width="120" />
        <el-table-column label="每周取餐日" min-width="160">
          <template #default="{ row }">{{ weekdayLabels(row.weekdays) }}</template>
        </el-table-column>
        <el-table-column prop="quantity" label="份数" width="70" />
        <el-table-column prop="startDate" label="开始日期" width="110" />
      </el-table>
    </section>
  </div>
</template>

<style scoped>
.subscription-page {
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
  margin: 12px 0 0;
  font-size: 13px;
  color: var(--muted);
}

.heading-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.summary-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 20px 24px;
  color: #f6f1e6;
  background:
    radial-gradient(circle at 92% 10%, rgba(232, 178, 122, 0.28), transparent 34%),
    linear-gradient(145deg, #133f35, #1b5748 58%, #164537);
  border-radius: 18px;
}

.summary-card div:first-child {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.summary-card span {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 11px;
  color: rgba(246, 241, 230, 0.72);
}

.summary-card strong {
  font-size: 38px;
  letter-spacing: -0.03em;
}

.summary-card small {
  font-size: 12px;
  font-weight: 500;
  color: rgba(246, 241, 230, 0.72);
}

.summary-note {
  font-size: 12px;
  color: rgba(246, 241, 230, 0.72);
}

.slot-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.slot-card {
  padding: 16px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--line);
  border-radius: 14px;
}

.slot-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--line);
}

.slot-head strong {
  font-size: 16px;
}

.slot-head span {
  font-size: 12px;
  color: var(--accent);
}

.slot-items {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-top: 10px;
  font-size: 12px;
}

.slot-items div {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  color: var(--muted);
}

.slot-items strong {
  color: var(--ink);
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

@media (max-width: 900px) {
  .slot-grid {
    grid-template-columns: 1fr;
  }
}
</style>
