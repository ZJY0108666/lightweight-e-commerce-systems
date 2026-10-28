<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { applyAfterSale } from '../api/afterSale'
import type { AfterSaleType, Order } from '../types'
import { formatPrice } from '../utils/format'

const props = defineProps<{
  modelValue: boolean
  order: Order
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
}>()

const router = useRouter()
const submitting = ref(false)
const form = reactive<{ type: AfterSaleType; reason: string }>({
  type: 'ONLY_REFUND',
  reason: '',
})

interface TypeOption {
  value: AfterSaleType
  label: string
  desc: string
}

const typeOptions = computed<TypeOption[]>(() => {
  if (props.order.status === 'PENDING_SHIPMENT') {
    return [
      {
        value: 'ONLY_REFUND',
        label: '仅退款',
        desc: '商品尚未发货；退款完成后回补库存。',
      },
    ]
  }
  if (props.order.status === 'COMPLETED') {
    return [
      {
        value: 'ONLY_REFUND',
        label: '仅退款',
        desc: '不寄回商品；退款完成后不回补库存。',
      },
      {
        value: 'RETURN_REFUND',
        label: '退货退款',
        desc: '寄回商品；商家确认收货后退款并回补库存。',
      },
      {
        value: 'EXCHANGE',
        label: '换货',
        desc: '寄回商品；商家收到后补发新的 SKU。',
      },
    ]
  }
  return []
})

watch(
  () => props.modelValue,
  (open) => {
    if (open) {
      form.type = typeOptions.value[0]?.value ?? 'ONLY_REFUND'
      form.reason = ''
    }
  },
)

async function submit() {
  if (typeOptions.value.length === 0) {
    ElMessage.warning('当前订单状态不支持申请售后')
    return
  }
  if (!form.reason.trim()) {
    ElMessage.warning('请填写售后原因')
    return
  }

  submitting.value = true
  try {
    const afterSale = await applyAfterSale(props.order.orderNo, {
      type: form.type,
      reason: form.reason.trim(),
    })
    emit('update:modelValue', false)
    await router.push({
      name: 'shop-after-sale-detail',
      params: { afterSaleNo: afterSale.afterSaleNo },
    })
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '售后申请失败')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    title="申请售后"
    width="560px"
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="order-summary">
      <span>订单 {{ order.orderNo }}</span>
      <strong>{{ formatPrice(order.totalCents) }}</strong>
    </div>

    <div class="type-list">
      <button
        v-for="option in typeOptions"
        :key="option.value"
        type="button"
        class="type-card"
        :class="{ active: form.type === option.value }"
        @click="form.type = option.value"
      >
        <span class="type-label">{{ option.label }}</span>
        <span class="type-desc">{{ option.desc }}</span>
      </button>
    </div>

    <div class="reason-field">
      <span class="field-label">售后原因</span>
      <el-input
        v-model="form.reason"
        type="textarea"
        :rows="4"
        maxlength="500"
        show-word-limit
        placeholder="请说明遇到的问题，方便商家处理"
      />
    </div>

    <p class="note">每笔订单最多申请一次售后；待收货期间不开放售后。</p>

    <template #footer>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="submit">提交申请</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.order-summary {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
  padding: 12px 14px;
  font-size: 12px;
  color: var(--muted);
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 10px;
}

.order-summary strong {
  font-size: 20px;
  color: var(--accent);
}

.type-list {
  display: grid;
  gap: 8px;
  margin-top: 18px;
}

.type-card {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px 14px;
  font: inherit;
  text-align: left;
  color: var(--ink);
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 10px;
  cursor: pointer;
  transition: border-color 0.18s ease, background 0.18s ease;
}

.type-card:hover,
.type-card.active {
  background: #eef6f2;
  border-color: var(--brand);
}

.type-label {
  font-size: 14px;
  font-weight: 600;
}

.type-desc {
  font-size: 11px;
  color: var(--muted);
}

.reason-field {
  display: grid;
  gap: 8px;
  margin-top: 18px;
}

.field-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--muted);
}

.note {
  margin: 14px 0 0;
  font-size: 11px;
  color: #9a9587;
}
</style>
