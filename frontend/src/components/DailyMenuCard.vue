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
import { formatPrice } from '../utils/format'
import { dietLabels, goalLabels } from '../utils/food'
import { shopProductPath } from '../utils/shopRoute'

const props = defineProps<{ item: DailyMenuItem; cutoffPassed: boolean; shopId: number | string }>()
const auth = useAuthStore()
const cart = useCartStore()
const router = useRouter()
const route = useRoute()
const adding = ref(false)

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
      <span v-else class="remaining-badge">还剩 {{ item.remaining }} 份</span>
    </RouterLink>
    <div class="menu-body">
      <div class="menu-title">
        <h3>{{ item.title }}</h3>
        <span>{{ formatPrice(item.priceCents) }}</span>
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
  background: rgba(255, 255, 255, 0.76);
  border: 1px solid var(--line);
  border-radius: 16px;
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}

.menu-card:hover {
  transform: translateY(-3px);
  box-shadow: 0 16px 30px rgba(31, 55, 47, 0.1);
}

.menu-card.soldOut {
  opacity: 0.72;
}

.menu-image {
  position: relative;
  display: block;
  aspect-ratio: 16 / 10;
  overflow: hidden;
  background: #e8e1d3;
}

.menu-image img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.remaining-badge,
.sold-badge {
  position: absolute;
  top: 10px;
  right: 10px;
  padding: 4px 9px;
  font-size: 10px;
  color: #fffaf0;
  background: rgba(19, 63, 53, 0.78);
  border-radius: 999px;
}

.sold-badge {
  background: rgba(120, 62, 55, 0.82);
}

.menu-body {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 7px;
  padding: 14px 15px 15px;
}

.menu-title {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
}

.menu-title h3 {
  margin: 0;
  font-size: 14px;
}

.menu-title span {
  font-size: 16px;
  font-weight: 700;
  color: var(--accent);
}

.menu-body p {
  min-height: 18px;
  margin: 0;
  font-size: 11px;
  color: var(--muted);
}

.menu-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.tag {
  padding: 2px 6px;
  font-size: 9px;
  border-radius: 999px;
}

.tag.nutrition {
  color: var(--brand);
  background: #e8f1ee;
}

.tag.goal {
  color: #9a5b22;
  background: #f7eadb;
}

.tag.diet {
  color: #4f6b3f;
  background: #edf3e5;
}

.tag.reserved {
  color: #96631c;
  background: #fdf6e7;
}

.menu-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: auto;
  padding-top: 4px;
}

.menu-note {
  font-size: 10px;
  color: #9a9587;
}
</style>
