<script setup lang="ts">
import { computed, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ShoppingCart } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { addCart } from '../api/cart'
import SafeImage from './SafeImage.vue'
import { useAuthStore } from '../stores/auth'
import { useCartStore } from '../stores/cart'
import type { DailyMenuItem } from '../types'
import { splitPrice } from '../utils/format'
import { dietLabels, goalLabels } from '../utils/food'
import { shopProductPath } from '../utils/shopRoute'

const props = defineProps<{ item: DailyMenuItem; cutoffPassed: boolean; shopId: number | string }>()
const auth = useAuthStore()
const cart = useCartStore()
const router = useRouter()
const route = useRoute()
const adding = ref(false)
const priceParts = computed(() => splitPrice(props.item.priceCents))

const disabled = computed(() =>
  props.item.soldOut || props.cutoffPassed || !props.item.defaultSkuId
)

async function addToCart() {
  if (disabled.value) return
  if (!auth.user) {
    ElMessage.warning('请先登录后再点餐')
    await router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  if (auth.user.role !== 'CONSUMER') {
    ElMessage.warning('只有消费者可以点餐')
    return
  }
  adding.value = true
  try {
    await addCart(props.item.defaultSkuId as number, 1)
    await cart.refresh()
    ElMessage.success('已加入购物车')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加入购物车失败')
  } finally {
    adding.value = false
  }
}
</script>

<template>
  <article class="menu-card" :class="{ soldOut: item.soldOut }">
    <RouterLink :to="shopProductPath(props.shopId, item.spuId)" class="menu-image">
      <SafeImage :src="item.mainImage" :alt="item.title" />
      <span v-if="item.soldOut" class="sold-badge">今日售罄</span>
      <span v-else class="remaining-badge tabular-nums">还剩 {{ item.remaining }} 份</span>
    </RouterLink>
    <div class="menu-body">
      <div class="menu-title">
        <h3>{{ item.title }}</h3>
        <span class="price tabular-nums">
          <span class="price-symbol">{{ priceParts.symbol }}</span>
          <span class="price-whole">{{ priceParts.whole }}</span>
          <span class="price-decimal">{{ priceParts.decimal }}</span>
        </span>
      </div>
      <p>{{ item.subtitle }}</p>
      <div class="menu-tags">
        <span v-if="item.calories > 0" class="tag nutrition">{{ item.calories }} kcal</span>
        <span v-if="item.proteinGrams > 0" class="tag nutrition">蛋白 {{ item.proteinGrams }}g</span>
        <span v-if="item.subscriptionPortions > 0" class="tag reserved">
          订阅预留 {{ item.subscriptionPortions }}
        </span>
        <span v-for="label in goalLabels(item.goalTags)" :key="label" class="tag goal">{{ label }}</span>
        <span v-for="label in dietLabels(item.dietTags).slice(0, 2)" :key="label" class="tag diet">{{ label }}</span>
      </div>
      <div class="menu-actions">
        <span v-if="cutoffPassed" class="menu-note">今日已截单</span>
        <span v-else-if="item.soldOut" class="menu-note">明天早点来</span>
        <span v-else class="menu-note">今日限量 · 售完即止</span>
        <el-button
          type="primary"
          size="small"
          :disabled="disabled"
          :loading="adding"
          @click="addToCart"
        >
          <el-icon><ShoppingCart /></el-icon>
          加入购物车
        </el-button>
      </div>
    </div>
  </article>
</template>

<style scoped>
.menu-card {
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-xs);
  transition:
    transform 0.26s var(--ease-out),
    box-shadow 0.26s var(--ease-out),
    border-color 0.26s var(--ease-out);
}

.menu-card:hover {
  transform: translateY(-3px);
  border-color: rgba(31, 111, 92, 0.24);
  box-shadow: var(--shadow-hover);
}

.menu-card.soldOut {
  opacity: 0.72;
}

.menu-image {
  position: relative;
  display: block;
  aspect-ratio: 16 / 10;
  overflow: hidden;
  background: #eae4d7;
}

.menu-image :deep(img) {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.45s var(--ease-out);
}

.menu-card:hover .menu-image :deep(img) {
  transform: scale(1.04);
}

.remaining-badge,
.sold-badge {
  position: absolute;
  top: 10px;
  right: 10px;
  padding: 4px 10px;
  font-size: 11px;
  font-weight: 500;
  color: #fffaf0;
  background: rgba(19, 63, 53, 0.82);
  border-radius: var(--radius-pill);
  backdrop-filter: blur(6px);
}

.sold-badge {
  background: rgba(120, 62, 55, 0.86);
}

.menu-body {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 8px;
  padding: 15px 16px 16px;
}

.menu-title {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
}

.menu-title h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 650;
  line-height: 1.35;
  color: var(--ink);
}

.price {
  display: inline-flex;
  align-items: baseline;
  flex: 0 0 auto;
  color: var(--accent);
  letter-spacing: -0.02em;
}

.price-symbol {
  font-size: 12px;
  font-weight: 600;
  margin-right: 1px;
}

.price-whole {
  font-size: 18px;
  font-weight: 700;
  line-height: 1;
}

.price-decimal {
  font-size: 12px;
  font-weight: 500;
}

.menu-body p {
  display: -webkit-box;
  min-height: 34px;
  margin: 0;
  overflow: hidden;
  font-size: 12px;
  line-height: 1.45;
  color: var(--muted);
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.menu-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}

.tag {
  padding: 3px 8px;
  font-size: 11px;
  font-weight: 500;
  line-height: 1.35;
  border-radius: var(--radius-pill);
}

.tag.nutrition {
  color: var(--brand-deep);
  background: #e8f3ee;
}

.tag.goal {
  color: #b45b25;
  background: #fdf1e7;
}

.tag.diet {
  color: #3f6236;
  background: #edf4e7;
}

.tag.reserved {
  color: #b45b25;
  background: #fdf1e7;
}

.menu-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: auto;
  padding-top: 6px;
}

.menu-note {
  font-size: 12px;
  color: var(--muted);
}
</style>
