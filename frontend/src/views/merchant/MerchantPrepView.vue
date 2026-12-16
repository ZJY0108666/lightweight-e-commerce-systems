<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Download, KnifeFork, Printer, Refresh } from '@element-plus/icons-vue'
import PrepPurchaseDialog from '../../components/prep/PrepPurchaseDialog.vue'
import PrepRecipeDialog from '../../components/prep/PrepRecipeDialog.vue'
import PrepSnapshotPanel, {
  type PrepItemDelta,
  type PrepPurchaseDelta,
} from '../../components/prep/PrepSnapshotPanel.vue'
import { fetchPrepSummary, lockSnapshot, resetPurchase } from '../../api/prep'
import type { MerchantPrepItem, MerchantPrepSummary, PurchaseLine } from '../../types'
import { buildPrepCsv, downloadCsv, formatQuantity, prepCsvFileName } from '../../utils/prep'

const KEY_SEP = String.fromCharCode(0)

function isoDate(date: Date): string {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function dayOffset(offset: number): string {
  const date = new Date()
  date.setDate(date.getDate() + offset)
  return isoDate(date)
}

const today = isoDate(new Date())
const tomorrow = dayOffset(1)

const selectedDate = ref(today)
const summary = ref<MerchantPrepSummary | null>(null)
const loading = ref(false)
const locking = ref(false)

const recipeVisible = ref(false)
const recipeItem = ref<MerchantPrepItem | null>(null)
const purchaseVisible = ref(false)

const items = computed(() => summary.value?.items ?? [])
const purchaseLines = computed(() => summary.value?.purchaseLines ?? [])
const missingRecipes = computed(() => summary.value?.missingRecipes ?? [])
const suggestedMap = computed(() => {
  const map = new Map<string, number>()
  for (const line of summary.value?.suggestedPurchaseLines ?? []) {
    map.set(lineKey(line.name, line.unit), line.quantity)
  }
  return map
})
const lockedSnapshot = computed(() => summary.value?.lockedSnapshot ?? null)
const lockedItems = computed(() => lockedSnapshot.value?.items ?? [])
const displayPurchaseLines = computed(() => (
  lockedSnapshot.value ? lockedSnapshot.value.purchaseLines : purchaseLines.value
))
const displayPurchaseNote = computed(() => (
  lockedSnapshot.value ? lockedSnapshot.value.purchaseNote : summary.value?.purchaseNote ?? null
))
const displayTotals = computed(() => {
  const current = summary.value
  if (!current) {
    return { totalPortions: 0, subscriptionPortions: 0, soldCount: 0 }
  }
  if (current.lockedSnapshot) {
    return {
      totalPortions: current.lockedSnapshot.totalPortions,
      subscriptionPortions: current.lockedSnapshot.subscriptionPortions,
      soldCount: current.lockedSnapshot.soldCount,
    }
  }
  return {
    totalPortions: current.totalPortions,
    subscriptionPortions: current.subscriptionPortions,
    soldCount: current.soldCount,
  }
})
const itemDeltas = computed<PrepItemDelta[]>(() => {
  const current = summary.value
  const locked = lockedSnapshot.value
  if (!current || !locked) return []
  const liveById = new Map(current.items.map((item) => [item.spuId, item]))
  const lockedById = new Map(locked.items.map((item) => [item.spuId, item]))
  const ids = new Set<number>([...liveById.keys(), ...lockedById.keys()])
  const deltas: PrepItemDelta[] = []
  for (const spuId of ids) {
    const live = liveById.get(spuId)
    const before = lockedById.get(spuId)
    const delta = (live?.totalPortions ?? 0) - (before?.totalPortions ?? 0)
    if (delta !== 0) {
      deltas.push({ spuId, title: live?.title ?? before?.title ?? '商品', delta })
    }
  }
  return deltas
})
const purchaseDeltas = computed<PrepPurchaseDelta[]>(() => {
  const current = summary.value
  const locked = lockedSnapshot.value
  if (!current || !locked) return []
  const toMap = (lines: PurchaseLine[]) => {
    const map = new Map<string, PurchaseLine>()
    for (const line of lines) {
      map.set(lineKey(line.name, line.unit), line)
    }
    return map
  }
  const live = toMap(current.purchaseLines)
  const before = toMap(locked.purchaseLines)
  const keys = new Set<string>([...live.keys(), ...before.keys()])
  const deltas: PrepPurchaseDelta[] = []
  for (const key of keys) {
    const liveLine = live.get(key)
    const lockedLine = before.get(key)
    const delta = (liveLine?.quantity ?? 0) - (lockedLine?.quantity ?? 0)
    if (Math.abs(delta) > 0.0005) {
      deltas.push({
        name: liveLine?.name ?? lockedLine?.name ?? '',
        unit: liveLine?.unit ?? lockedLine?.unit ?? '',
        delta,
      })
    }
  }
  return deltas
})

const cutoffLabel = computed(() => {
  const value = summary.value?.cutoffAt
  if (!value) return ''
  return `${formatDateTime(value)} 截单`
})

const generatedLabel = computed(() => {
  const value = summary.value?.generatedAt
  return value ? `更新于 ${formatDateTime(value)}` : ''
})

function formatDateTime(value: string): string {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  const month = date.getMonth() + 1
  const day = date.getDate()
  const hours = String(date.getHours()).padStart(2, '0')
  const minutes = String(date.getMinutes()).padStart(2, '0')
  return `${month}月${day}日 ${hours}:${minutes}`
}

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
    summary.value = await fetchPrepSummary(selectedDate.value)
  } catch (error) {
    summary.value = null
    ElMessage.error(error instanceof Error ? error.message : '备餐数据加载失败')
  } finally {
    loading.value = false
  }
}

function printSheet() {
  window.print()
}

async function lockSnapshotNow() {
  if (!summary.value) return
  const current = summary.value
  const alreadyLocked = !!current.lockedSnapshot
  let message: string
  if (alreadyLocked) {
    message = '重新锁定会用当前数据覆盖锁定版，之前打印的旧版将失效。'
  } else if (!current.published) {
    message = '当天菜单未发布，锁定版只包含当前订阅；确定锁定？'
  } else if (!current.cutoffPassed) {
    message = '截单时间还没到，提前锁定后，新增/取消只显示为差值。确定锁定？'
  } else {
    message = '锁定后，打印和导出以这份为准；后续变动只显示为差值。确定锁定？'
  }
  try {
    await ElMessageBox.confirm(
      message,
      alreadyLocked ? '重新锁定备餐单' : '锁定备餐单',
      {
        type: 'warning',
        confirmButtonText: alreadyLocked ? '重新锁定' : '锁定',
      },
    )
  } catch {
    return
  }
  locking.value = true
  try {
    summary.value = await lockSnapshot(current.date)
    ElMessage.success(alreadyLocked ? '已重新锁定' : '备餐单已锁定')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '锁定失败')
  } finally {
    locking.value = false
  }
}

function liveItemFor(spuId: number): MerchantPrepItem | undefined {
  return items.value.find((item) => item.spuId === spuId)
}

function exportCsv() {
  if (!summary.value) return
  downloadCsv(prepCsvFileName(summary.value.date), buildPrepCsv(summary.value))
}

function openRecipe(item: MerchantPrepItem) {
  recipeItem.value = item
  recipeVisible.value = true
}

function openRecipeBySpu(spuId: number) {
  const item = items.value.find((entry) => entry.spuId === spuId)
  if (item) {
    openRecipe(item)
  }
}

function lineKey(name: string, unit: string): string {
  return `${name}${KEY_SEP}${unit}`
}

function suggestedText(line: Pick<PurchaseLine, 'name' | 'unit'>): string {
  const value = suggestedMap.value.get(lineKey(line.name, line.unit))
  return value === undefined ? '自定义' : `建议 ${formatQuantity(value)}`
}

async function resetPurchaseList() {
  if (!summary.value) return
  try {
    await ElMessageBox.confirm(
      '恢复后，采购单将以系统建议为准，当前手动调整会丢失。',
      '恢复系统建议',
      { type: 'warning', confirmButtonText: '恢复建议' },
    )
  } catch {
    return
  }
  try {
    summary.value = await resetPurchase(summary.value.date)
    ElMessage.success('已恢复系统建议')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '恢复失败')
  }
}

onMounted(load)
watch(selectedDate, load)
</script>

<template>
  <div class="prep-page" v-loading="loading">
    <header class="page-heading">
      <div>
        <p class="eyebrow">PREP CENTER</p>
        <h1>备餐中心</h1>
        <p class="heading-sub">
          把截单后的订单与订阅，合成一张厨房能直接用的备餐单和采购单。
        </p>
        <p v-if="summary" class="sheet-meta">{{ summary.shopName }} · {{ summary.date }}</p>
      </div>
      <div class="heading-actions no-print">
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
        <el-button @click="printSheet">
          <el-icon><Printer /></el-icon>
          打印
        </el-button>
        <el-button @click="exportCsv">
          <el-icon><Download /></el-icon>
          导出 CSV
        </el-button>
        <el-button text :loading="loading" aria-label="刷新" @click="load">
          <el-icon><Refresh /></el-icon>
        </el-button>
      </div>
    </header>

    <template v-if="summary">
      <PrepSnapshotPanel
        :summary="summary"
        :locked-snapshot="lockedSnapshot"
        :locking="locking"
        :item-deltas="itemDeltas"
        :purchase-deltas="purchaseDeltas"
        :cutoff-label="cutoffLabel"
        :generated-label="generatedLabel"
        :format-date-time="formatDateTime"
        @lock="lockSnapshotNow"
      >
        <section class="stat-grid">
          <article class="stat-card primary">
            <span>预计备餐</span>
            <strong>{{ displayTotals.totalPortions }}</strong>
            <small>份 · {{ lockedSnapshot ? '锁定版' : `${summary.items.length} 款商品` }}</small>
          </article>
          <article class="stat-card">
            <span>订阅</span>
            <strong>{{ displayTotals.subscriptionPortions }}</strong>
            <small>份 · 已计入备餐</small>
          </article>
          <article class="stat-card">
            <span>已售</span>
            <strong>{{ displayTotals.soldCount }}</strong>
            <small>份 · 来自当天菜单</small>
          </article>
          <article class="stat-card" :class="{ warn: summary.missingRecipes.length > 0 }">
            <span>缺配方</span>
            <strong>{{ summary.missingRecipes.length }}</strong>
            <small>款 · 影响系统建议</small>
          </article>
        </section>
      </PrepSnapshotPanel>

      <section class="prep-grid">
        <article class="panel prep-panel">
          <header class="panel-head">
            <div>
              <p class="eyebrow">KITCHEN SHEET</p>
              <h2>
                备餐单
                <span v-if="lockedSnapshot" class="custom-badge lock-badge">锁定版</span>
              </h2>
            </div>
            <span class="panel-note">
              {{ lockedSnapshot ? lockedItems.length : items.length }} 款 · 合计 {{ displayTotals.totalPortions }} 份
            </span>
          </header>

          <div v-if="lockedSnapshot && lockedItems.length > 0" class="table-wrap">
            <table class="prep-table">
              <thead>
                <tr>
                  <th>商品</th>
                  <th class="num">已售</th>
                  <th class="num">订阅</th>
                  <th class="num">合计</th>
                  <th>自提时段</th>
                  <th class="recipe-col">配方</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="item in lockedItems" :key="item.spuId">
                  <td>
                    <div class="dish-cell">
                      <img v-if="item.mainImage" :src="item.mainImage" :alt="item.title" />
                      <div>
                        <strong>{{ item.title }}</strong>
                        <span v-if="!item.onMenu" class="dish-tag">仅订阅</span>
                      </div>
                    </div>
                  </td>
                  <td class="num" data-label="已售">{{ item.soldCount }}</td>
                  <td class="num" data-label="订阅">{{ item.subscriptionPortions }}</td>
                  <td class="num total-cell" data-label="合计">{{ item.totalPortions }}</td>
                  <td data-label="自提时段">
                    <div class="slot-tags">
                      <span>{{ item.slotsText || '—' }}</span>
                    </div>
                  </td>
                  <td class="recipe-col" data-label="配方">
                    <button
                      v-if="liveItemFor(item.spuId)"
                      type="button"
                      class="recipe-button"
                      @click="openRecipeBySpu(item.spuId)"
                    >
                      编辑配方
                    </button>
                    <span v-else class="muted">—</span>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>

          <div v-else-if="!lockedSnapshot && items.length > 0" class="table-wrap">
            <table class="prep-table">
              <thead>
                <tr>
                  <th>商品</th>
                  <th class="num">已售</th>
                  <th class="num">订阅</th>
                  <th class="num">合计</th>
                  <th>自提时段</th>
                  <th class="recipe-col">配方</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="item in items" :key="item.spuId">
                  <td>
                    <div class="dish-cell">
                      <img v-if="item.mainImage" :src="item.mainImage" :alt="item.title" />
                      <div>
                        <strong>{{ item.title }}</strong>
                        <span v-if="!item.onMenu" class="dish-tag">仅订阅</span>
                      </div>
                    </div>
                  </td>
                  <td class="num" data-label="已售">{{ item.soldCount }}</td>
                  <td class="num" data-label="订阅">{{ item.subscriptionPortions }}</td>
                  <td class="num total-cell" data-label="合计">{{ item.totalPortions }}</td>
                  <td data-label="自提时段">
                    <div class="slot-tags">
                      <span v-for="slot in item.slots" :key="slot.slot">
                        {{ slot.slot }} × {{ slot.portions }}
                      </span>
                      <span v-if="item.slots.length === 0" class="muted">—</span>
                    </div>
                  </td>
                  <td class="recipe-col" data-label="配方">
                    <button
                      type="button"
                      class="recipe-button"
                      :class="{ missing: item.recipeCount === 0 }"
                      @click="openRecipe(item)"
                    >
                      {{ item.recipeCount > 0 ? `配方 ${item.recipeCount} 项` : '补配方' }}
                    </button>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>

          <div v-else class="empty-state">
            <el-icon :size="28"><KnifeFork /></el-icon>
            <strong>
              {{ lockedSnapshot ? '锁定版没有需要备餐的商品' : '这一天还没有需要备餐的订单或订阅' }}
            </strong>
            <p>
              {{
                lockedSnapshot
                  ? '这是锁定时的状态；锁单后的新增会显示在上方变动里。'
                  : '发布当天菜单、有顾客订阅或支付后，这里会自动汇总。'
              }}
            </p>
          </div>

          <p class="panel-footnote">
            {{
              lockedSnapshot
                ? '当前显示锁定版；配方/采购单的调整只影响实时数据，重新锁定后才会进入厨房单。'
                : '数据实时汇总；截单后建议锁定并打印或导出留档。已售份数来自当天菜单的支付计数。'
            }}
          </p>
        </article>

        <article class="panel purchase-panel">
          <header class="panel-head">
            <div>
              <p class="eyebrow">PURCHASE LIST</p>
              <h2>
                采购单
                <span v-if="lockedSnapshot" class="custom-badge lock-badge">锁定版</span>
                <span v-else-if="summary.purchaseCustomized" class="custom-badge">商家已调整</span>
              </h2>
            </div>
            <div class="panel-actions">
              <span class="panel-note">{{ displayPurchaseLines.length }} 种原料</span>
              <button type="button" class="text-action no-print" @click="purchaseVisible = true">
                调整采购单
              </button>
              <button
                v-if="summary.purchaseCustomized"
                type="button"
                class="text-action subtle no-print"
                @click="resetPurchaseList"
              >
                恢复建议
              </button>
            </div>
          </header>

          <p v-if="displayPurchaseNote" class="purchase-note">
            采购备注：{{ displayPurchaseNote }}
          </p>

          <div v-if="displayPurchaseLines.length > 0" class="table-wrap">
            <table class="purchase-table">
              <thead>
                <tr>
                  <th>原料</th>
                  <th class="num">用量</th>
                  <th>单位</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="line in displayPurchaseLines" :key="`${line.name}-${line.unit}`">
                  <td>{{ line.name }}</td>
                  <td class="num quantity-cell">
                    <span>{{ formatQuantity(line.quantity) }}</span>
                    <small
                      v-if="summary.purchaseCustomized && !lockedSnapshot"
                      class="suggested-qty"
                    >
                      {{ suggestedText(line) }}
                    </small>
                  </td>
                  <td>{{ line.unit }}</td>
                </tr>
              </tbody>
            </table>
          </div>

          <div v-else class="empty-state compact">
            <el-icon :size="24"><KnifeFork /></el-icon>
            <strong>
              {{
                lockedSnapshot
                  ? '锁定版的采购单为空'
                  : summary.purchaseCustomized
                    ? '这一天的采购单已调整为 0 项'
                    : '还没有可计算的采购量'
              }}
            </strong>
            <p>
              {{
                lockedSnapshot
                  ? '这是锁定时的状态；重新锁定会更新为当前实时采购单。'
                  : summary.purchaseCustomized
                    ? '点「调整采购单」可以添加原料，或恢复系统建议。'
                    : '给备餐单里的商品补上配方，就会自动汇总原料。'
              }}
            </p>
          </div>

          <div v-if="missingRecipes.length > 0" class="missing-recipes">
            <p>
              <strong>还缺配方</strong>
              ：这些商品会计入备餐{{
                lockedSnapshot
                  ? '；仅影响实时建议，锁定版采购单不受影响。'
                  : summary.purchaseCustomized
                    ? '；仅影响系统建议，当前采购单以你的调整为准。'
                    : '，但不会出现在采购单里。'
              }}
            </p>
            <div class="missing-list">
              <button
                v-for="missing in missingRecipes"
                :key="missing.spuId"
                type="button"
                @click="openRecipeBySpu(missing.spuId)"
              >
                {{ missing.title }} · {{ missing.totalPortions }} 份
              </button>
            </div>
          </div>

          <p class="panel-footnote">
            {{
              lockedSnapshot
                ? '当前显示锁定版；调整实时采购单后需重新锁定，才会更新厨房单。'
                : '系统建议 = 每份用量 × 合计备餐份数；最终采购量由商家确认，不含损耗与安全库存。'
            }}
          </p>
        </article>
      </section>
    </template>

    <div v-else-if="!loading" class="load-failed">
      <p>备餐数据暂时加载不出来。</p>
      <el-button @click="load">重新加载</el-button>
    </div>

    <PrepRecipeDialog
      v-model="recipeVisible"
      :item="recipeItem"
      @saved="load"
    />

    <PrepPurchaseDialog
      v-model="purchaseVisible"
      :date="summary?.date ?? ''"
      :lines="summary?.purchaseLines ?? []"
      :note="summary?.purchaseNote ?? null"
      :customized="summary?.purchaseCustomized ?? false"
      :suggested-lines="summary?.suggestedPurchaseLines ?? []"
      @saved="summary = $event"
    />
  </div>
</template>

<style scoped>
.prep-page {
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

.sheet-meta {
  margin: 8px 0 0;
  font-size: 12px;
  color: var(--brand);
  font-weight: 600;
}

.heading-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.stat-card {
  display: grid;
  gap: 6px;
  padding: 18px 20px;
  background: rgba(255, 255, 255, 0.78);
  border: 1px solid var(--line);
  border-radius: 16px;
}

.stat-card > span {
  font-size: 12px;
  color: var(--muted);
  letter-spacing: 0.04em;
}

.stat-card strong {
  font-family: var(--mono);
  font-size: 32px;
  line-height: 1.1;
  font-weight: 700;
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

.stat-card.warn {
  border-color: #efd9a7;
  background: #fdf7ea;
}

.stat-card.warn strong {
  color: #96631c;
}

.prep-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.55fr) minmax(300px, 0.85fr);
  gap: 16px;
  align-items: start;
}

.panel {
  background: rgba(255, 255, 255, 0.82);
  border: 1px solid var(--line);
  border-radius: 18px;
  padding: 20px 22px 18px;
  box-shadow: 0 12px 30px rgba(31, 55, 47, 0.04);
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

.panel-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.text-action {
  padding: 0;
  font: inherit;
  font-size: 12px;
  font-weight: 600;
  color: var(--brand);
  background: transparent;
  border: 0;
  cursor: pointer;
}

.text-action:hover {
  text-decoration: underline;
  text-underline-offset: 3px;
}

.text-action.subtle {
  color: #8a968f;
  font-weight: 500;
}

.custom-badge {
  display: inline-block;
  margin-left: 8px;
  padding: 2px 8px;
  font-size: 10px;
  font-weight: 500;
  color: #96631c;
  background: #fdf6e7;
  border: 1px solid #efd9a7;
  border-radius: 999px;
  vertical-align: middle;
}

.custom-badge.lock-badge {
  color: var(--brand);
  background: #eef6f2;
  border-color: #cfe2dc;
}

.purchase-note {
  margin: 0 0 10px;
  padding: 8px 10px;
  font-size: 12px;
  line-height: 1.6;
  color: #7a5a24;
  background: #fdf6e7;
  border: 1px solid #efd9a7;
  border-radius: 8px;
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

.num {
  text-align: right;
  font-family: var(--mono);
  font-variant-numeric: tabular-nums;
}

.total-cell {
  font-size: 15px;
  font-weight: 700;
  color: var(--brand);
}

.dish-cell {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 170px;
}

.dish-cell img {
  width: 42px;
  height: 42px;
  flex: 0 0 auto;
  object-fit: cover;
  border-radius: 10px;
  background: #efe9db;
}

.dish-cell strong {
  display: block;
  font-size: 13px;
  font-weight: 600;
}

.dish-tag {
  display: inline-block;
  margin-top: 3px;
  padding: 1px 6px;
  font-size: 10px;
  color: #96631c;
  background: #fdf6e7;
  border: 1px solid #efd9a7;
  border-radius: 999px;
}

.slot-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  min-width: 130px;
}

.slot-tags span {
  padding: 2px 8px;
  font-size: 11px;
  color: #4d6158;
  background: #eef3ec;
  border-radius: 999px;
  white-space: nowrap;
}

.muted {
  color: #b3aa96;
}

.recipe-col {
  width: 96px;
  text-align: right;
}

.recipe-button {
  padding: 5px 9px;
  font: inherit;
  font-size: 12px;
  font-weight: 600;
  color: var(--brand);
  background: #eef6f2;
  border: 1px solid #cfe2dc;
  border-radius: 8px;
  cursor: pointer;
  transition: background 0.18s ease, transform 0.18s ease;
}

.recipe-button:hover {
  background: #e0efe8;
  transform: translateY(-1px);
}

.recipe-button.missing {
  color: #a44934;
  background: #fbeee8;
  border-color: #efc7c0;
}

.quantity-cell {
  font-size: 15px;
  font-weight: 600;
}

.suggested-qty {
  display: block;
  margin-top: 2px;
  font-size: 10px;
  font-weight: 400;
  color: #9a9587;
  white-space: nowrap;
}

.panel-footnote {
  margin: 14px 0 0;
  padding-top: 12px;
  font-size: 11px;
  line-height: 1.7;
  color: #8a968f;
  border-top: 1px solid #f0ebdf;
}

.empty-state {
  display: grid;
  justify-items: center;
  gap: 8px;
  padding: 44px 20px 38px;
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
  max-width: 320px;
  margin: 0;
  font-size: 12px;
  line-height: 1.7;
}

.empty-state.compact {
  padding: 26px 12px;
}

.missing-recipes {
  margin-top: 14px;
  padding: 13px 14px;
  background: #fdf6e7;
  border: 1px solid #efd9a7;
  border-radius: 12px;
}

.missing-recipes p {
  margin: 0;
  font-size: 12px;
  line-height: 1.7;
  color: #7a5a24;
}

.missing-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 9px;
}

.missing-list button {
  padding: 4px 9px;
  font: inherit;
  font-size: 11px;
  color: #96631c;
  background: #fffaf0;
  border: 1px solid #efd9a7;
  border-radius: 999px;
  cursor: pointer;
}

.missing-list button:hover {
  background: #fff3d9;
}

.load-failed {
  padding: 60px 20px;
  text-align: center;
  color: var(--muted);
}

@media (max-width: 1080px) {
  .prep-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 720px) {
  .prep-table thead {
    display: none;
  }

  .prep-table,
  .prep-table tbody,
  .prep-table tr,
  .prep-table td {
    display: block;
    width: 100%;
  }

  .prep-table tr {
    padding: 8px 0 10px;
    border-bottom: 1px solid #eee8da;
  }

  .prep-table tr:last-child {
    border-bottom: 0;
  }

  .prep-table td {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    padding: 3px 0;
    border: 0;
  }

  .prep-table td::before {
    content: attr(data-label);
    flex: 0 0 auto;
    font-size: 11px;
    font-weight: 500;
    color: var(--muted);
  }

  .prep-table td:first-child {
    padding-bottom: 8px;
  }

  .prep-table td:first-child::before {
    content: none;
  }

  .prep-table .recipe-col {
    width: auto;
    text-align: right;
  }

  .prep-table .slot-tags {
    min-width: 0;
    justify-content: flex-end;
  }
}

@media (max-width: 640px) {
  .page-heading {
    align-items: flex-start;
  }

  .heading-actions {
    width: 100%;
  }

  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .panel {
    padding: 16px 14px;
  }

  .panel-head {
    flex-wrap: wrap;
  }

  .panel-actions {
    width: 100%;
    justify-content: flex-start;
  }
}

@media print {
  :global(.merchant-header),
  :global(.merchant-footer),
  :global(.el-overlay),
  .no-print {
    display: none !important;
  }

  :global(.merchant-main) {
    width: 100% !important;
    max-width: none !important;
    padding: 0 !important;
  }

  :global(body),
  :global(.merchant-shell) {
    background: #fff !important;
  }

  .recipe-col {
    display: none !important;
  }

  .prep-page {
    gap: 10px;
  }

  .page-heading {
    align-items: flex-start;
  }

  .sheet-meta {
    color: #333;
  }

  .stat-grid {
    display: flex;
    gap: 8px;
  }

  .stat-card {
    flex: 1;
    padding: 10px 12px;
    background: #fff !important;
    border: 1px solid #333 !important;
    box-shadow: none;
  }

  .stat-card strong {
    font-size: 22px;
    color: #000 !important;
  }

  .stat-card > span,
  .stat-card small {
    color: #444 !important;
  }

  .prep-grid {
    display: block;
  }

  .panel {
    margin-bottom: 10px;
    padding: 12px;
    background: #fff;
    border: 1px solid #333;
    box-shadow: none;
    break-inside: avoid;
  }

  .table-wrap {
    overflow: visible;
  }

  table {
    min-width: 0;
    font-size: 11px;
  }

  th,
  td {
    padding: 5px 7px;
  }

  .dish-cell img {
    display: none;
  }

  .suggested-qty {
    display: none !important;
  }

  .recipe-button {
    padding: 0;
    color: #000;
    background: transparent;
    border: 0;
  }

  .panel-footnote {
    color: #444;
  }

  .missing-recipes {
    background: #fff;
    border: 1px solid #333;
  }

  @page {
    size: A4;
    margin: 12mm;
  }
}
</style>
