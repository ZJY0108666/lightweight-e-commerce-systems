<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import SafeImage from './SafeImage.vue'
import { addCart } from '../api/cart'
import { useCartStore } from '../stores/cart'
import { useHealthStore } from '../stores/health'
import type { ProductDetail, SkuInfo } from '../types'
import { formatPrice } from '../utils/format'
import { matchDishHealth } from '../utils/healthMatch'

const props = defineProps<{
  modelValue: boolean
  product: ProductDetail | null
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  added: []
}>()

const cart = useCartStore()
const health = useHealthStore()

const selectedSkuId = ref<number | null>(null)
const quantity = ref(1)
const submitting = ref(false)

watch(
  () => [props.modelValue, props.product] as const,
  ([open, prod]) => {
    if (!open || !prod) return
    const firstInStock = prod.skus.find((sku) => sku.stock > 0) ?? prod.skus[0]
    selectedSkuId.value = firstInStock?.id ?? null
    quantity.value = 1
  },
)

const currentSku = computed<SkuInfo | undefined>(() =>
  props.product?.skus.find((sku) => sku.id === selectedSkuId.value),
)

const healthMatch = computed(() =>
  props.product
    ? matchDishHealth(props.product, health.profile)
    : { matchedGoal: false, matchedAllergens: [] },
)

function selectSku(sku: SkuInfo) {
  if (sku.stock <= 0) return
  selectedSkuId.value = sku.id
  quantity.value = 1
}

function close() {
  emit('update:modelValue', false)
}

async function submit() {
  if (!props.product || !currentSku.value || currentSku.value.stock <= 0) return
  if (healthMatch.value.matchedAllergens.length > 0) {
    try {
      await ElMessageBox.confirm(
        `该餐品含有你标注的过敏原（${healthMatch.value.matchedAllergens.join('、')}），确定仍要加入购物车吗？`,
        '过敏原提醒',
        {
          type: 'warning',
          confirmButtonText: '确认加购',
          cancelButtonText: '再看看',
        },
      )
    } catch {
      return
    }
  }
  submitting.value = true
  try {
    await addCart(currentSku.value.id, quantity.value)
    await cart.notifyAdded()
    ElMessage.success(`已将「${props.product.title}」加入购物车`)
    emit('added')
    close()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加入购物车失败')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    title="选择规格与份数"
    width="420px"
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div v-if="product" class="quick-add-body">
      <div class="product-preview">
        <SafeImage :src="product.mainImage" :alt="product.title" />
        <div class="preview-info">
          <strong>{{ product.title }}</strong>
          <div class="preview-meta tabular-nums">
            <span class="preview-price">{{ formatPrice(currentSku?.priceCents ?? product.priceCents) }}</span>
            <span v-if="product.calories > 0" class="preview-cal">{{ product.calories }} kcal</span>
          </div>
          <small class="tabular-nums">
            {{ currentSku && currentSku.stock > 0 ? `当前规格库存 ${currentSku.stock} 件` : '已售罄' }}
          </small>
        </div>
      </div>

      <el-alert
        v-if="healthMatch.matchedAllergens.length > 0"
        type="warning"
        :closable="false"
        show-icon
        :title="`含过敏原：${healthMatch.matchedAllergens.join('、')}`"
      />

      <div class="sku-section">
        <span class="label">选择规格</span>
        <div class="sku-list">
          <button
            v-for="sku in product.skus"
            :key="sku.id"
            type="button"
            class="sku-chip"
            :class="{ active: selectedSkuId === sku.id, disabled: sku.stock <= 0 }"
            :disabled="sku.stock <= 0"
            @click="selectSku(sku)"
          >
            <span>{{ sku.name }}</span>
            <small class="tabular-nums">{{ formatPrice(sku.priceCents) }}</small>
          </button>
        </div>
      </div>

      <div class="qty-section">
        <span class="label">购买份数</span>
        <el-input-number
          v-model="quantity"
          :min="1"
          :max="Math.min(99, currentSku?.stock ?? 1)"
          :disabled="!currentSku || currentSku.stock <= 0"
        />
      </div>
    </div>

    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button
        type="primary"
        :loading="submitting"
        :disabled="!currentSku || currentSku.stock <= 0"
        @click="submit"
      >
        加入购物车
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.quick-add-body {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.product-preview {
  display: flex;
  gap: 14px;
  align-items: center;
}

.product-preview :deep(img) {
  width: 78px;
  height: 64px;
  flex: 0 0 auto;
  object-fit: cover;
  border-radius: 12px;
  background: #eae4d7;
}

.preview-info {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.preview-info strong {
  font-size: 15px;
  color: var(--ink);
}

.preview-meta {
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.preview-price {
  font-size: 17px;
  font-weight: 700;
  color: var(--accent);
}

.preview-cal {
  padding: 2px 7px;
  font-size: 11px;
  color: var(--brand-deep);
  background: #e8f3ee;
  border-radius: var(--radius-pill);
}

.preview-info small {
  font-size: 12px;
  color: var(--muted);
}

.label {
  display: block;
  margin-bottom: 8px;
  font-size: 12px;
  font-weight: 600;
  color: var(--muted);
}

.sku-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.sku-chip {
  display: inline-flex;
  align-items: baseline;
  gap: 6px;
  padding: 8px 12px;
  font: inherit;
  font-size: 13px;
  color: var(--ink);
  background: #f8f6f0;
  border: 1px solid var(--line);
  border-radius: 10px;
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
}

.sku-chip.active {
  color: var(--brand-deep);
  background: #e8f3ee;
  border-color: var(--brand);
}

.sku-chip.disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.qty-section {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.qty-section .label {
  margin-bottom: 0;
}
</style>
