<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { submitReview } from '../api/review'
import type { OrderItem } from '../types'
import { formatPrice } from '../utils/format'

const props = defineProps<{
  modelValue: boolean
  orderNo: string
  item: OrderItem | null
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  submitted: []
}>()

const rating = ref(5)
const content = ref('')
const submitting = ref(false)

watch(
  () => props.modelValue,
  (visible) => {
    if (visible) {
      rating.value = 5
      content.value = ''
    }
  },
)

function close() {
  emit('update:modelValue', false)
}

async function submit() {
  if (!props.item) return
  const text = content.value.trim()
  if (!text) {
    ElMessage.warning('请填写评价内容')
    return
  }
  submitting.value = true
  try {
    await submitReview(props.orderNo, {
      orderItemId: props.item.id,
      rating: rating.value,
      content: text,
    })
    ElMessage.success('评价已发布')
    emit('submitted')
    close()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '评价提交失败')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    title="评价商品"
    width="480px"
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div v-if="item" class="review-target">
      <img :src="item.mainImage" :alt="item.spuTitle" />
      <div>
        <strong>{{ item.spuTitle }}</strong>
        <span>{{ item.skuName }} · {{ formatPrice(item.priceCents) }} × {{ item.quantity }}</span>
      </div>
    </div>

    <el-form label-position="top" class="review-form">
      <el-form-item label="评分">
        <el-rate v-model="rating" :texts="['很差', '较差', '一般', '满意', '非常满意']" show-text />
      </el-form-item>
      <el-form-item label="评价内容">
        <el-input
          v-model="content"
          type="textarea"
          :rows="4"
          maxlength="500"
          show-word-limit
          placeholder="说说商品的口味、包装或配送体验（最多 500 字）"
        />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="submit">发布评价</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.review-target {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px;
  margin-bottom: 18px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 12px;
}

.review-target img {
  width: 62px;
  height: 52px;
  object-fit: cover;
  border-radius: 8px;
  background: #e8e1d3;
}

.review-target div {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.review-target strong {
  font-size: 13px;
}

.review-target span {
  font-size: 11px;
  color: var(--muted);
}

.review-form :deep(.el-form-item) {
  margin-bottom: 16px;
}
</style>
