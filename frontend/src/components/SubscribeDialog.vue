<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createSubscription } from '../api/subscription'
import type { DailyMenuItem } from '../types'
import { formatPrice } from '../utils/format'
import { weekdayOptions } from '../utils/weekday'

const props = defineProps<{ modelValue: boolean; items: DailyMenuItem[] }>()
const emit = defineEmits<{ 'update:modelValue': [value: boolean]; created: [] }>()

const slots = ['11:30-12:00', '12:00-12:30', '12:30-13:00']
const weekdayCodes = ['SUN', 'MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT']

function isoDate(date: Date): string {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function today(): string {
  return isoDate(new Date())
}

function nextStartDate(weekdays: string[]): string {
  const date = new Date()
  date.setHours(12, 0, 0, 0)
  for (let i = 0; i < 8; i++) {
    if (weekdays.includes(weekdayCodes[date.getDay()])) {
      return isoDate(date)
    }
    date.setDate(date.getDate() + 1)
  }
  return today()
}

const form = reactive({
  spuId: null as number | null,
  pickupSlot: '12:00-12:30',
  weekdays: ['MON', 'TUE', 'WED', 'THU', 'FRI'] as string[],
  startDate: today(),
  quantity: 1,
})
const submitting = ref(false)
const autoStart = ref(true)

const selectedItem = computed(() => props.items.find((item) => item.spuId === form.spuId) ?? null)
const unitPriceCents = computed(() => selectedItem.value?.priceCents ?? 0)
const weeklyPortions = computed(() => form.quantity * form.weekdays.length)
const weeklyPriceCents = computed(() => unitPriceCents.value * weeklyPortions.value)

watch(
  () => props.modelValue,
  (visible) => {
    if (!visible) return
    form.spuId = props.items[0]?.spuId ?? null
    form.pickupSlot = '12:00-12:30'
    form.weekdays = ['MON', 'TUE', 'WED', 'THU', 'FRI']
    autoStart.value = true
    form.startDate = nextStartDate(form.weekdays)
    form.quantity = 1
  },
)

watch(
  () => [...form.weekdays],
  () => {
    if (autoStart.value && form.weekdays.length) {
      form.startDate = nextStartDate(form.weekdays)
    }
  },
)

function close() {
  emit('update:modelValue', false)
}

async function submit() {
  if (!form.spuId) {
    ElMessage.warning('请选择订阅商品')
    return
  }
  if (!form.weekdays.length) {
    ElMessage.warning('请至少选择一个取餐日')
    return
  }
  const title = selectedItem.value?.title ?? '所选菜品'
  try {
    await ElMessageBox.confirm(
      `「${title}」单份参考价 ${formatPrice(unitPriceCents.value)}，每周 ${weeklyPortions.value} 份，每周预估 ${formatPrice(weeklyPriceCents.value)}（模拟预付生效）。确认开通订阅吗？`,
      '确认费用并模拟支付',
      {
        confirmButtonText: '确认支付并订阅',
        cancelButtonText: '取消',
        type: 'info',
      },
    )
  } catch {
    return
  }
  submitting.value = true
  try {
    await createSubscription({
      spuId: form.spuId,
      pickupSlot: form.pickupSlot,
      weekdays: form.weekdays,
      startDate: form.startDate,
      quantity: form.quantity,
    })
    ElMessage.success('午餐订阅已生效，可在个人中心管理')
    emit('created')
    close()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '订阅失败')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    title="订阅午餐"
    width="520px"
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <el-form label-position="top">
      <el-form-item label="订阅商品">
        <el-select v-model="form.spuId" style="width: 100%" placeholder="选择今日菜单商品">
          <el-option
            v-for="item in items"
            :key="item.spuId"
            :label="`${item.title} · ${formatPrice(item.priceCents)} · ${item.calories} kcal`"
            :value="item.spuId"
          />
        </el-select>
      </el-form-item>
      <div class="form-two">
        <el-form-item label="自提时段">
          <el-select v-model="form.pickupSlot" style="width: 100%">
            <el-option v-for="slot in slots" :key="slot" :label="slot" :value="slot" />
          </el-select>
        </el-form-item>
        <el-form-item label="开始日期">
          <el-date-picker
            v-model="form.startDate"
            type="date"
            value-format="YYYY-MM-DD"
            :clearable="false"
            style="width: 100%"
            @change="autoStart = false"
          />
        </el-form-item>
      </div>
      <el-form-item label="每周取餐日">
        <el-checkbox-group v-model="form.weekdays">
          <el-checkbox v-for="option in weekdayOptions" :key="option.value" :value="option.value">
            {{ option.label }}
          </el-checkbox>
        </el-checkbox-group>
        <p class="weekday-hint">默认从下一个取餐日开始；也可以手动改开始日期。</p>
      </el-form-item>
      <el-form-item label="每餐份数">
        <el-input-number v-model="form.quantity" :min="1" :max="5" controls-position="right" />
      </el-form-item>
    </el-form>
    <div v-if="selectedItem" class="fee-summary">
      <div class="fee-row">
        <span>单份参考价</span>
        <strong>{{ formatPrice(unitPriceCents) }}</strong>
      </div>
      <div class="fee-row">
        <span>每周预估（{{ weeklyPortions }} 份）</span>
        <strong class="fee-total">{{ formatPrice(weeklyPriceCents) }}</strong>
      </div>
      <p class="fee-note">支付方式：模拟预付（确认后立即生成取餐排期，可随时暂停或取消）</p>
    </div>
    <el-alert
      type="info"
      show-icon
      :closable="false"
      title="按周预约自提：单份按商品当前最低在售规格计价，确认支付后生效。"
    />
    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="submit">确认费用并支付</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.form-two {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.weekday-hint {
  margin: 6px 0 0;
  font-size: 11px;
  color: var(--muted);
}

.fee-summary {
  display: grid;
  gap: 8px;
  margin-bottom: 14px;
  padding: 12px 14px;
  background: var(--surface-soft, #f7f5ee);
  border: 1px solid var(--line);
  border-radius: 10px;
}

.fee-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 13px;
  color: var(--ink);
}

.fee-total {
  font-size: 16px;
  color: var(--brand);
}

.fee-note {
  margin: 2px 0 0;
  font-size: 11px;
  color: var(--muted);
}
</style>
