<script setup lang="ts">
import { computed } from 'vue'
import { Lock } from '@element-plus/icons-vue'
import type { MerchantPrepSummary, PrepSnapshot } from '../../types'
import { formatQuantity } from '../../utils/prep'

export interface PrepItemDelta {
  spuId: number
  title: string
  delta: number
}

export interface PrepPurchaseDelta {
  name: string
  unit: string
  delta: number
}

const props = defineProps<{
  summary: MerchantPrepSummary
  lockedSnapshot: PrepSnapshot | null
  locking: boolean
  itemDeltas: PrepItemDelta[]
  purchaseDeltas: PrepPurchaseDelta[]
  cutoffLabel: string
  generatedLabel: string
  formatDateTime: (value: string) => string
}>()

const emit = defineEmits<{
  lock: []
}>()

const hasDeltas = computed(() => props.itemDeltas.length > 0 || props.purchaseDeltas.length > 0)
</script>

<template>
  <section
    class="cutoff-banner"
    :class="{ passed: summary.cutoffPassed, unpublished: !summary.published, locked: lockedSnapshot }"
  >
    <span class="cutoff-dot" aria-hidden="true"></span>
    <div class="cutoff-copy">
      <strong>
        {{
          lockedSnapshot
            ? '已锁定'
            : summary.published
              ? (summary.cutoffPassed ? '已截单' : '未截单')
              : '当天菜单未发布'
        }}
      </strong>
      <p v-if="lockedSnapshot">
        锁定于 {{ formatDateTime(lockedSnapshot.lockedAt) }} · {{ lockedSnapshot.lockedByName ?? '商家' }}；打印/导出使用锁定版
      </p>
      <p v-else-if="summary.cutoffAt">
        {{ cutoffLabel }} · {{ summary.cutoffPassed ? '建议现在打印或导出留档' : '截单前订单还会变化' }}
      </p>
      <p v-else>订阅仍会计入备餐；发布菜单后，已售订单也会一并统计。</p>
    </div>
    <div class="cutoff-actions">
      <span class="generated-at">{{ generatedLabel }}</span>
      <el-button
        size="small"
        class="no-print"
        :type="lockedSnapshot ? 'default' : 'primary'"
        :loading="locking"
        @click="emit('lock')"
      >
        <el-icon><Lock /></el-icon>
        {{ lockedSnapshot ? '重新锁定' : '锁定备餐单' }}
      </el-button>
    </div>
  </section>

  <slot />

  <section v-if="lockedSnapshot" class="panel delta-panel no-print">
    <header class="delta-head">
      <div>
        <p class="eyebrow">SINCE LOCK</p>
        <h2>锁单后变动</h2>
      </div>
      <span class="panel-note">仅提示，不影响锁定版</span>
    </header>
    <div v-if="!hasDeltas" class="delta-empty">锁单后暂无变动。</div>
    <ul v-else class="delta-list">
      <li v-for="delta in itemDeltas" :key="`item-${delta.spuId}`">
        <span>{{ delta.title }}</span>
        <strong :class="{ up: delta.delta > 0, down: delta.delta < 0 }">
          {{ delta.delta > 0 ? '+' : '' }}{{ delta.delta }} 份
        </strong>
      </li>
      <li v-for="delta in purchaseDeltas" :key="`purchase-${delta.name}-${delta.unit}`">
        <span>{{ delta.name }}（采购）</span>
        <strong :class="{ up: delta.delta > 0, down: delta.delta < 0 }">
          {{ delta.delta > 0 ? '+' : '' }}{{ formatQuantity(delta.delta) }} {{ delta.unit }}
        </strong>
      </li>
    </ul>
    <div class="delta-foot">
      <span>重新锁定后，厨房单才会更新。</span>
      <button type="button" class="text-action" @click="emit('lock')">重新锁定</button>
    </div>
  </section>
</template>

<style scoped>
.eyebrow {
  margin: 0 0 8px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.cutoff-banner {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 18px;
  background: #fbf9f2;
  border: 1px solid var(--line);
  border-left: 3px solid var(--brand);
  border-radius: 12px;
}

.cutoff-banner.passed {
  border-left-color: var(--accent);
  background: #fdf7ef;
}

.cutoff-banner.unpublished {
  border-left-color: #b3aa96;
  background: #f7f4ea;
}

.cutoff-banner.locked {
  border-left-color: var(--brand);
  background: #eef6f2;
}

.cutoff-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-shrink: 0;
}

.cutoff-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: var(--brand);
  box-shadow: 0 0 0 4px rgba(31, 111, 92, 0.12);
  flex: 0 0 auto;
}

.cutoff-banner.passed .cutoff-dot {
  background: var(--accent);
  box-shadow: 0 0 0 4px rgba(201, 122, 67, 0.14);
}

.cutoff-banner.unpublished .cutoff-dot {
  background: #9c927d;
  box-shadow: 0 0 0 4px rgba(156, 146, 125, 0.14);
}

.cutoff-copy {
  flex: 1;
}

.cutoff-copy strong {
  font-size: 14px;
  letter-spacing: 0.02em;
}

.cutoff-copy p {
  margin: 3px 0 0;
  font-size: 12px;
  color: var(--muted);
}

.generated-at {
  font-size: 11px;
  color: #8a968f;
  white-space: nowrap;
}

.panel {
  background: rgba(255, 255, 255, 0.82);
  border: 1px solid var(--line);
  border-radius: 18px;
  padding: 20px 22px 18px;
  box-shadow: 0 12px 30px rgba(31, 55, 47, 0.04);
}

.delta-panel {
  padding-top: 16px;
  padding-bottom: 14px;
}

.delta-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
}

.delta-head h2 {
  margin: 0;
  font-size: 20px;
  letter-spacing: -0.02em;
}

.panel-note {
  font-size: 12px;
  color: var(--muted);
  white-space: nowrap;
}

.delta-list {
  display: grid;
  gap: 2px;
  margin: 6px 0 0;
  padding: 0;
  list-style: none;
}

.delta-list li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 7px 0;
  font-size: 13px;
  border-bottom: 1px solid #f0ebdf;
}

.delta-list li:last-child {
  border-bottom: 0;
}

.delta-list strong {
  font-family: var(--mono);
  font-size: 13px;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.delta-list strong.up {
  color: #a44934;
}

.delta-list strong.down {
  color: var(--brand);
}

.delta-empty {
  padding: 8px 0;
  font-size: 12px;
  color: var(--muted);
}

.delta-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-top: 8px;
  padding-top: 10px;
  font-size: 11px;
  color: #8a968f;
  border-top: 1px solid #f0ebdf;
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

@media (max-width: 640px) {
  .panel {
    padding: 16px 14px;
  }

  .cutoff-banner {
    align-items: flex-start;
    flex-wrap: wrap;
  }

  .cutoff-actions {
    width: 100%;
    justify-content: space-between;
  }

  .generated-at {
    width: auto;
    padding-left: 0;
  }

  .delta-foot {
    align-items: flex-start;
    flex-direction: column;
    gap: 6px;
  }
}

@media print {
  .no-print {
    display: none !important;
  }

  .cutoff-banner {
    border: 1px solid #333;
    background: #fff;
    padding: 8px 12px;
  }
}
</style>
