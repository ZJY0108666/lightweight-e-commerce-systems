<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Clock, Dish, Refresh } from '@element-plus/icons-vue'
import DailyMenuCard from '../../components/DailyMenuCard.vue'
import NutritionistDialog from '../../components/NutritionistDialog.vue'
import SubscribeDialog from '../../components/SubscribeDialog.vue'
import { fetchDailyMenu } from '../../api/menu'
import { useAuthStore } from '../../stores/auth'
import type { DailyMenu } from '../../types'
import { shopProductsPath } from '../../utils/shopRoute'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const shopId = computed(() => String(route.params.shopId ?? ''))
const productsPath = computed(() => shopProductsPath(shopId.value))
const menu = ref<DailyMenu | null>(null)
const loading = ref(false)
const now = ref(Date.now())
const subscribeVisible = ref(false)
const nutritionVisible = ref(false)
let timer: number | undefined

const cutoffPassed = computed(() => {
  if (!menu.value?.cutoffAt) return true
  return now.value > new Date(menu.value.cutoffAt).getTime()
})

const countdown = computed(() => {
  if (!menu.value?.cutoffAt) return '—'
  const remaining = new Date(menu.value.cutoffAt).getTime() - now.value
  if (remaining <= 0) return '今日已截单'
  const total = Math.ceil(remaining / 1000)
  const hours = Math.floor(total / 3600)
  const minutes = Math.floor((total % 3600) / 60)
  const seconds = total % 60
  const pad = (value: number) => String(value).padStart(2, '0')
  return `${pad(hours)}:${pad(minutes)}:${pad(seconds)}`
})

onMounted(() => {
  load()
  timer = window.setInterval(() => {
    now.value = Date.now()
  }, 1000)
})
watch(shopId, load)

onUnmounted(() => {
  if (timer !== undefined) window.clearInterval(timer)
})

async function load() {
  loading.value = true
  try {
    menu.value = await fetchDailyMenu(shopId.value)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '今日菜单加载失败')
    await router.replace('/shops')
  } finally {
    loading.value = false
  }
}

function openSubscribe() {
  if (!auth.user) {
    ElMessage.warning('请先登录后再订阅午餐')
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  if (auth.user.role !== 'CONSUMER') {
    ElMessage.warning('只有消费者可以订阅午餐')
    return
  }
  subscribeVisible.value = true
}

function openNutritionist() {
  if (!auth.user) {
    ElMessage.warning('请先登录后再咨询 AI 营养师')
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  if (auth.user.role !== 'CONSUMER') {
    ElMessage.warning('只有消费者可以咨询 AI 营养师')
    return
  }
  nutritionVisible.value = true
}
</script>

<template>
  <div class="menu-page" v-loading="loading">
    <header class="menu-hero">
      <div>
        <p class="eyebrow">TODAY'S MENU</p>
        <h1>今日菜单</h1>
        <p class="heading-sub">
          每日限量 · 售完即止。想吃什么，今天就来。
        </p>
      </div>
      <div class="cutoff-card">
        <span class="cutoff-pill" :class="{ passed: cutoffPassed }">
          <el-icon><Clock /></el-icon>
          <template v-if="cutoffPassed">今日已截单 · 明日现做提前约</template>
          <template v-else>
            距今日截单还剩 <strong class="tabular-nums">{{ countdown }}</strong>
          </template>
        </span>
        <small>{{ menu?.pickupNote || '下单后到店自提' }}</small>
        <div v-if="menu?.items.length" class="hero-actions">
          <el-button
            type="primary"
            plain
            size="small"
            class="subscribe-button"
            @click="openNutritionist"
          >
            <el-icon><Dish /></el-icon>
            AI 营养师
          </el-button>
          <el-button
            type="primary"
            plain
            size="small"
            class="subscribe-button"
            @click="openSubscribe"
          >
            订阅午餐
          </el-button>
        </div>
      </div>
    </header>

    <div class="menu-toolbar">
      <p v-if="menu?.cutoffAt" class="menu-date">
        {{ menu.date }} 供应 {{ menu.items.length }} 款
      </p>
      <el-button text :loading="loading" @click="load">
        <el-icon><Refresh /></el-icon>
        刷新菜单
      </el-button>
    </div>

    <div v-if="menu?.published && menu.items.length" class="menu-grid">
      <DailyMenuCard
        v-for="item in menu.items"
        :key="item.spuId"
        :item="item"
        :cutoff-passed="cutoffPassed"
        :shop-id="shopId"
      />
    </div>

    <el-empty v-else description="今日菜单还没有发布，先看看全部商品吧">
      <el-button type="primary" plain @click="router.push(productsPath)">去商品列表</el-button>
    </el-empty>

    <SubscribeDialog v-model="subscribeVisible" :items="menu?.items ?? []" @created="load" />
    <NutritionistDialog v-model="nutritionVisible" :shop-id="shopId" />
  </div>
</template>

<style scoped>
.menu-page {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.menu-hero {
  display: grid;
  grid-template-columns: 1.4fr 0.6fr;
  gap: 24px;
  align-items: end;
  padding: 32px;
  color: #f6f1e6;
  background:
    radial-gradient(circle at 88% 12%, rgba(232, 178, 122, 0.3), transparent 34%),
    linear-gradient(145deg, #133f35, #1b5748 58%, #164537);
  border-radius: 22px;
}

.eyebrow {
  margin: 0 0 9px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: #e0b07e;
}

.menu-hero h1 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: clamp(32px, 4vw, 46px);
  letter-spacing: -0.02em;
}

.heading-sub {
  margin: 12px 0 0;
  font-size: 13px;
  color: rgba(246, 241, 230, 0.72);
}

.cutoff-card {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 18px;
  background: rgba(255, 255, 255, 0.12);
  border: 1px solid rgba(255, 255, 255, 0.22);
  border-radius: var(--radius-card);
  backdrop-filter: blur(12px);
}

.cutoff-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  font-size: 13px;
  color: #fffaf0;
  background: rgba(21, 77, 64, 0.55);
  border: 1px solid rgba(255, 255, 255, 0.2);
  border-radius: var(--radius-pill);
}

.cutoff-pill strong {
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 0.02em;
  color: #f6d9b2;
}

.cutoff-pill.passed {
  color: #fce2da;
  background: rgba(154, 62, 50, 0.52);
  border-color: rgba(252, 226, 218, 0.25);
}

.cutoff-card small {
  font-size: 11px;
  line-height: 1.5;
  color: rgba(246, 241, 230, 0.68);
}

.hero-actions {
  display: flex;
  gap: 8px;
  margin-top: 8px;
}

.hero-actions .subscribe-button {
  flex: 1;
  margin-top: 0;
  margin-left: 0;
  color: #f6f1e6;
  border-color: rgba(246, 241, 230, 0.5);
  background: transparent;
}

.menu-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 0;
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}

.menu-date {
  margin: 0;
  font-size: 12px;
  color: var(--muted);
}

.menu-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

@media (max-width: 900px) {
  .menu-hero {
    grid-template-columns: 1fr;
  }

  .menu-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 560px) {
  .menu-grid {
    grid-template-columns: 1fr;
  }
}
</style>
