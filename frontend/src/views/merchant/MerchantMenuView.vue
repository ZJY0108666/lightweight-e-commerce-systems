<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Dish, Refresh } from '@element-plus/icons-vue'
import { fetchMerchantDailyMenu, saveMerchantDailyMenu } from '../../api/menu'
import { fetchMerchantSubscriptions } from '../../api/subscription'
import type { DailyMenuCandidate, MerchantDailyMenu } from '../../types'
import { formatPrice } from '../../utils/format'
import { dietLabels, goalLabels } from '../../utils/food'

interface MenuRow extends DailyMenuCandidate {
  selected: boolean
  quota: number
  soldCount: number
  subscriptionPortions: number
}

function isoDate(date: Date): string {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

const selectedDate = ref(isoDate(new Date()))
const menu = ref<MerchantDailyMenu | null>(null)
const rows = ref<MenuRow[]>([])
const cutoffAt = ref('')
const pickupNote = ref('')
const published = ref(false)
const loading = ref(false)
const saving = ref(false)
const subscriptionTotal = ref(0)

onMounted(load)
watch(selectedDate, load)

async function load() {
  loading.value = true
  try {
    const data = await fetchMerchantDailyMenu(selectedDate.value)
    const subscriptions = await fetchMerchantSubscriptions(selectedDate.value).catch(() => null)
    const subscriptionBySpu = new Map<number, number>()
    for (const subscription of subscriptions?.subscriptions ?? []) {
      subscriptionBySpu.set(subscription.spuId,
        (subscriptionBySpu.get(subscription.spuId) ?? 0) + subscription.quantity)
    }
    subscriptionTotal.value = subscriptions?.totalPortions ?? 0
    menu.value = data
    cutoffAt.value = data.cutoffAt
    pickupNote.value = data.pickupNote ?? ''
    published.value = data.published
    rows.value = data.candidates.map((candidate) => {
      const item = data.items.find((entry) => entry.spuId === candidate.spuId)
      return {
        ...candidate,
        selected: candidate.selected,
        quota: candidate.quota > 0 ? candidate.quota : Math.min(candidate.totalStock, 20),
        soldCount: item?.soldCount ?? 0,
        subscriptionPortions: subscriptionBySpu.get(candidate.spuId) ?? 0,
      }
    })
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '菜单加载失败')
  } finally {
    loading.value = false
  }
}

function selectedCount(): number {
  return rows.value.filter((row) => row.selected).length
}

async function save() {
  const selected = rows.value.filter((row) => row.selected)
  if (published.value && selected.length === 0) {
    ElMessage.warning('发布菜单至少需要选择一款商品')
    return
  }
  const overStock = selected.find((row) => row.quota > row.totalStock)
  if (overStock) {
    ElMessage.warning(`「${overStock.title}」份数不能超过当前库存 ${overStock.totalStock} 份`)
    return
  }
  const belowSold = selected.find(
    (row) => row.quota < row.soldCount + row.subscriptionPortions,
  )
  if (belowSold) {
    ElMessage.warning(
      `「${belowSold.title}」份数不能低于已售 ${belowSold.soldCount} 份 + 订阅预留 ${belowSold.subscriptionPortions} 份`,
    )
    return
  }
  if (!cutoffAt.value) {
    ElMessage.warning('请设置截单时间')
    return
  }
  saving.value = true
  try {
    await saveMerchantDailyMenu({
      date: selectedDate.value,
      cutoffAt: cutoffAt.value,
      pickupNote: pickupNote.value.trim(),
      published: published.value,
      items: selected.map((row, index) => ({
        spuId: row.spuId,
        quota: Math.max(1, row.quota),
        sortOrder: index,
      })),
    })
    ElMessage.success('今日菜单已保存')
    await load()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '保存失败')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="menu-admin-page" v-loading="loading">
    <header class="page-heading">
      <div>
        <p class="eyebrow">DAILY MENU</p>
        <h1>今日菜单</h1>
        <p class="heading-sub">
          每天挑 6—8 款限量供应，设置截单时间和自提说明；消费者端会显示剩余份数。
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
        <el-button type="primary" :loading="saving" @click="save">
          <el-icon><Dish /></el-icon>
          保存菜单
        </el-button>
        <el-button text :loading="loading" aria-label="刷新" @click="load">
          <el-icon><Refresh /></el-icon>
        </el-button>
      </div>
    </header>

    <section class="panel config-panel">
      <div class="config-grid">
        <el-form-item label="截单时间">
          <el-date-picker
            v-model="cutoffAt"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            :clearable="false"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="自提说明">
          <el-input v-model="pickupNote" maxlength="200" placeholder="例如：12:00—13:00 到店自提" />
        </el-form-item>
        <el-form-item label="发布状态">
          <el-switch
            v-model="published"
            active-text="已发布"
            inactive-text="草稿"
            inline-prompt
          />
        </el-form-item>
        <div class="config-summary">
          <span>已选</span>
          <strong>{{ selectedCount() }}</strong>
          <span>款 · 已售 {{ menu?.items.reduce((sum, item) => sum + item.soldCount, 0) ?? 0 }} 份</span>
          <span class="subscription-note">订阅备餐 {{ subscriptionTotal }} 份（不计入可售份数）</span>
        </div>
      </div>
    </section>

    <section class="panel">
      <div class="panel-heading">
        <div>
          <p class="eyebrow">CANDIDATES</p>
          <h2>选择今日供应</h2>
        </div>
        <span class="count-note">可选在售商品 · 份数售完即止</span>
      </div>

      <div class="candidate-grid">
        <article
          v-for="row in rows"
          :key="row.spuId"
          class="candidate"
          :class="{ selected: row.selected }"
        >
          <label class="candidate-head">
            <el-checkbox
              v-model="row.selected"
              :disabled="row.totalStock <= 0 && !row.selected"
            />
            <img :src="row.mainImage" :alt="row.title" />
            <div>
              <strong>{{ row.title }}</strong>
              <span>
                {{ formatPrice(row.priceCents) }} · 库存 {{ row.totalStock }}
                <em v-if="row.totalStock <= 0">已售罄</em>
              </span>
            </div>
          </label>
          <div class="candidate-tags">
            <span v-if="row.calories > 0">{{ row.calories }} kcal</span>
            <span v-if="row.proteinGrams > 0">蛋白 {{ row.proteinGrams }}g</span>
            <span v-for="label in goalLabels(row.goalTags)" :key="label">{{ label }}</span>
            <span v-for="label in dietLabels(row.dietTags).slice(0, 1)" :key="label">{{ label }}</span>
          </div>
          <div class="candidate-foot">
            <div class="quota-input">
              <span>份数</span>
              <el-input-number
                v-model="row.quota"
                :min="1"
                :max="Math.max(1, row.totalStock)"
                :disabled="row.totalStock <= 0"
                size="small"
                controls-position="right"
              />
            </div>
            <el-tag v-if="row.subscriptionPortions > 0" size="small" type="warning" effect="plain">
              订阅 {{ row.subscriptionPortions }}
            </el-tag>
            <el-tag v-if="row.soldCount > 0" size="small" type="success" effect="plain">
              已售 {{ row.soldCount }}
            </el-tag>
          </div>
        </article>
      </div>
    </section>
  </div>
</template>

<style scoped>
.menu-admin-page {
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
  flex-wrap: wrap;
}

.panel {
  padding: 20px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--line);
  border-radius: 16px;
}

.config-grid {
  display: grid;
  grid-template-columns: 1.2fr 1.8fr 0.8fr 1fr;
  gap: 16px;
  align-items: end;
}

.config-grid :deep(.el-form-item) {
  margin-bottom: 0;
}

.config-summary {
  display: flex;
  align-items: baseline;
  gap: 5px;
  padding-bottom: 8px;
  font-size: 11px;
  color: var(--muted);
}

.config-summary strong {
  font-size: 24px;
  color: var(--ink);
}

.subscription-note {
  flex-basis: 100%;
  color: #9a5b22;
}

.panel-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
}

.panel-heading h2 {
  margin: 0;
  font-size: 20px;
}

.count-note {
  font-size: 11px;
  color: var(--muted);
}

.candidate-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.candidate {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 12px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 12px;
}

.candidate.selected {
  border-color: var(--brand);
  box-shadow: 0 0 0 1px var(--brand) inset;
}

.candidate-head {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
}

.candidate-head img {
  width: 48px;
  height: 40px;
  object-fit: cover;
  border-radius: 7px;
  background: #e8e1d3;
}

.candidate-head div {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.candidate-head strong {
  overflow: hidden;
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.candidate-head span {
  font-size: 10px;
  color: var(--muted);
}

.candidate-head em {
  margin-left: 4px;
  font-style: normal;
  color: #c0392b;
}

.candidate-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  min-height: 18px;
}

.candidate-tags span {
  padding: 2px 6px;
  font-size: 9px;
  color: var(--muted);
  background: #f2efe7;
  border-radius: 999px;
}

.candidate-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: auto;
}

.quota-input {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 10px;
  color: var(--muted);
}

@media (max-width: 1100px) {
  .config-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .candidate-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .page-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .config-grid,
  .candidate-grid {
    grid-template-columns: 1fr;
  }
}
</style>
