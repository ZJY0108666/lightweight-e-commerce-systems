<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Dish } from '@element-plus/icons-vue'
import { addCart } from '../api/cart'
import { fetchNutritionistRecommendation } from '../api/nutrition'
import { useCartStore } from '../stores/cart'
import type { NutritionSuggestionItem, NutritionistRecommendation } from '../types'
import { formatPrice } from '../utils/format'

const props = defineProps<{
  modelValue: boolean
  shopId: string
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
}>()

const router = useRouter()
const cart = useCartStore()

const recommendation = ref<NutritionistRecommendation | null>(null)
const loading = ref(false)
const question = ref('')
const addingSkuId = ref<number | null>(null)
const seenSpuIds = ref<number[]>([])
const lastQuestion = ref('')

watch(
  () => props.modelValue,
  (visible) => {
    if (visible) {
      question.value = ''
      lastQuestion.value = ''
      seenSpuIds.value = []
      recommendation.value = null
      load(false)
    }
  },
)

function close() {
  emit('update:modelValue', false)
}

async function load(rotate = false) {
  if (loading.value) return
  const normalizedQuestion = question.value.trim()
  const questionChanged = normalizedQuestion !== lastQuestion.value
  const prevIds = recommendation.value?.items.map((item) => item.spuId) ?? []

  if (!rotate || questionChanged) {
    seenSpuIds.value = []
  } else if (prevIds.length > 0) {
    const merged = new Set(seenSpuIds.value)
    prevIds.forEach((id) => merged.add(id))
    seenSpuIds.value = [...merged]
  }

  loading.value = true
  try {
    const next = await fetchNutritionistRecommendation(
      props.shopId,
      normalizedQuestion || undefined,
      seenSpuIds.value,
    )
    const nextIds = next.items.map((item) => item.spuId)
    recommendation.value = next
    lastQuestion.value = normalizedQuestion

    if (rotate && !questionChanged && prevIds.length > 0) {
      const changed =
        nextIds.length !== prevIds.length || nextIds.some((id, idx) => id !== prevIds[idx])
      if (changed) {
        ElMessage.success('已为你换一组搭配')
      } else {
        seenSpuIds.value = []
        ElMessage.info('今日可搭配菜品较少，已展示全部合适组合')
      }
    }
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '营养师开小差了，请稍后再试')
  } finally {
    loading.value = false
  }
}

async function add(item: NutritionSuggestionItem) {
  if (!item.defaultSkuId) {
    ElMessage.warning('该菜品暂不可购买')
    return
  }
  addingSkuId.value = item.defaultSkuId
  try {
    await addCart(item.defaultSkuId, 1)
    await cart.notifyAdded()
    ElMessage.success(`已把「${item.title}」加入购物车`)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加入购物车失败')
  } finally {
    addingSkuId.value = null
  }
}

function goHealthProfile() {
  close()
  router.push({ name: 'shop-profile', query: { tab: 'health' } })
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    width="min(680px, 94vw)"
    class="nutrition-dialog"
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <template #header>
      <div class="nutrition-head">
        <div class="nutrition-avatar">
          <el-icon><Dish /></el-icon>
        </div>
        <div class="nutrition-title">
          <strong>AI 营养师</strong>
          <span>{{ recommendation?.healthSummary || '正在读取你的健康档案…' }}</span>
        </div>
        <el-tag
          v-if="recommendation"
          :type="recommendation.aiGenerated ? 'success' : 'info'"
          effect="plain"
          size="small"
        >
          {{ recommendation.aiGenerated ? 'AI 生成' : '规则推荐' }}
        </el-tag>
      </div>
    </template>

    <div v-loading="loading" class="nutrition-body">
      <el-alert
        v-if="recommendation && !recommendation.profileConfigured"
        type="info"
        :closable="false"
        show-icon
        class="profile-alert"
      >
        <span>你还没有填写健康档案，当前按通用午餐为你推荐。</span>
        <el-button link type="primary" @click="goHealthProfile">去填写健康档案</el-button>
      </el-alert>

      <template v-if="recommendation">
        <div class="target-row">
          <span>今日目标 {{ recommendation.mealCalorieTarget }} kcal / {{ recommendation.mealProteinTargetGrams }} g 蛋白</span>
          <span>已推荐 {{ recommendation.totalCalories }} kcal / {{ recommendation.totalProteinGrams }} g 蛋白</span>
        </div>

        <div v-if="recommendation.items.length" class="nutrition-items">
          <article v-for="item in recommendation.items" :key="item.spuId" class="nutrition-item">
            <img :src="item.mainImage" :alt="item.title" />
            <div class="nutrition-item-main">
              <strong>{{ item.title }}</strong>
              <span class="item-reason">{{ item.reason }}</span>
              <span v-if="item.remaining <= 5" class="item-remaining">仅剩 {{ item.remaining }} 份</span>
            </div>
            <div class="nutrition-item-actions">
              <span class="item-price">{{ formatPrice(item.priceCents) }}</span>
              <el-button
                size="small"
                type="primary"
                plain
                :disabled="!item.defaultSkuId"
                :loading="addingSkuId === item.defaultSkuId"
                @click="add(item)"
              >
                加购
              </el-button>
            </div>
          </article>
        </div>
        <el-empty v-else :image-size="70" :description="recommendation.summary" />

        <div v-if="recommendation.items.length" class="nutrition-answer">
          <p class="answer-label">NUTRITIONIST'S ADVICE</p>
          <p class="answer-text">{{ recommendation.summary }}</p>
        </div>

        <p class="nutrition-disclaimer">{{ recommendation.disclaimer }}</p>
      </template>

      <div class="nutrition-ask">
        <el-input
          v-model="question"
          maxlength="200"
          placeholder="想问点什么？比如「下午想加一杯饮品」"
          @keyup.enter="load(false)"
        />
        <el-button type="primary" :loading="loading" @click="load(true)">重新推荐</el-button>
      </div>
    </div>
  </el-dialog>
</template>

<style scoped>
.nutrition-head {
  display: flex;
  align-items: center;
  gap: 12px;
}

.nutrition-avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 42px;
  height: 42px;
  font-size: 22px;
  color: #f6f1e6;
  background: linear-gradient(145deg, #133f35, #1b5748);
  border-radius: 50%;
}

.nutrition-title {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 3px;
}

.nutrition-title strong {
  font-size: 17px;
}

.nutrition-title span {
  font-size: 11px;
  color: var(--muted);
}

.nutrition-body {
  min-height: 220px;
}

.profile-alert {
  margin-bottom: 14px;
}

.target-row {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 8px;
  padding: 10px 12px;
  margin-bottom: 12px;
  font-size: 11px;
  color: var(--muted);
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 10px;
}

.nutrition-items {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.nutrition-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--line);
  border-radius: 12px;
}

.nutrition-item img {
  width: 66px;
  height: 54px;
  object-fit: cover;
  border-radius: 8px;
  background: #e8e1d3;
}

.nutrition-item-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.nutrition-item-main strong {
  font-size: 13px;
}

.item-reason {
  font-size: 11px;
  color: var(--muted);
}

.item-remaining {
  font-size: 10px;
  color: #b44935;
}

.nutrition-item-actions {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
}

.item-price {
  font-family: var(--mono);
  font-size: 13px;
  font-weight: 600;
  color: var(--accent);
}

.nutrition-answer {
  margin-top: 14px;
  padding: 14px;
  background: #eef4f1;
  border-radius: 12px;
}

.answer-label {
  margin: 0 0 6px;
  font-size: 9px;
  font-weight: 700;
  letter-spacing: 0.16em;
  color: var(--brand);
}

.answer-text {
  margin: 0;
  font-size: 12px;
  line-height: 1.8;
  color: var(--ink);
  white-space: pre-wrap;
}

.nutrition-disclaimer {
  margin: 12px 0 0;
  font-size: 10px;
  line-height: 1.6;
  color: #9a9587;
}

.nutrition-ask {
  display: flex;
  gap: 8px;
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--line);
}

@media (max-width: 560px) {
  .nutrition-item {
    align-items: flex-start;
  }

  .nutrition-item-actions {
    flex-direction: row;
    align-items: center;
  }

  .nutrition-ask {
    flex-direction: column;
  }
}
</style>
