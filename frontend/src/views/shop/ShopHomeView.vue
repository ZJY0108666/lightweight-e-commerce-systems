<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ArrowRight, CircleCheck, Dish, MagicStick } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import DailyMenuCard from '../../components/DailyMenuCard.vue'
import ProductCard from '../../components/ProductCard.vue'
import { fetchCategories, fetchProducts, fetchShop } from '../../api/catalog'
import { fetchDailyMenu } from '../../api/menu'
import { useAuthStore } from '../../stores/auth'
import type { Category, DailyMenu, ProductSummary, ShopInfo } from '../../types'
import { shopMenuPath, shopPlanPath, shopProductsPath } from '../../utils/shopRoute'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const shopId = computed(() => String(route.params.shopId ?? ''))
const productsPath = computed(() => shopProductsPath(shopId.value))
const menuPath = computed(() => shopMenuPath(shopId.value))
const planPath = computed(() => shopPlanPath(shopId.value))

const shop = ref<ShopInfo | null>(null)
const categories = ref<Category[]>([])
const products = ref<ProductSummary[]>([])
const dailyMenu = ref<DailyMenu | null>(null)
const loading = ref(false)
const now = ref(Date.now())
let timer: number | undefined

const menuCutoffPassed = computed(() => {
  if (!dailyMenu.value?.cutoffAt) return true
  return now.value > new Date(dailyMenu.value.cutoffAt).getTime()
})

onMounted(() => {
  load()
  timer = window.setInterval(() => {
    now.value = Date.now()
  }, 1000)
})
onUnmounted(() => {
  if (timer !== undefined) window.clearInterval(timer)
})
watch(shopId, load)

async function load() {
  loading.value = true
  try {
    const [shopInfo, categoryList, productPage, menu] = await Promise.all([
      fetchShop(shopId.value),
      fetchCategories(),
      fetchProducts(shopId.value, { page: 1, size: 8 }),
      fetchDailyMenu(shopId.value).catch(() => null),
    ])
    shop.value = shopInfo
    categories.value = categoryList
    products.value = productPage.items
    dailyMenu.value = menu
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '商城加载失败')
    await router.replace('/shops')
  } finally {
    loading.value = false
  }
}

function goCategory(categoryId: number) {
  router.push({
    name: 'shop-products',
    params: { shopId: shopId.value },
    query: { categoryId: String(categoryId) },
  })
}

function goPrimaryAction() {
  if (auth.user) {
    router.push({ name: 'shop-orders' })
  } else {
    router.push({ name: 'login', query: { redirect: '/shop/orders' } })
  }
}
</script>

<template>
  <div class="home-page" v-loading="loading">
    <section class="hero">
      <div class="hero-copy">
        <p class="eyebrow">TODAY'S LIGHT KITCHEN</p>
        <h1>{{ shop?.name ?? '店铺' }}</h1>
        <p class="hero-intro">
          {{ shop?.intro ?? '新鲜、轻负担的日常餐食。' }}
        </p>
        <div class="hero-actions">
          <el-button type="primary" size="large" @click="router.push(productsPath)">
            开始选购
            <el-icon class="btn-icon"><ArrowRight /></el-icon>
          </el-button>
          <el-button size="large" plain @click="goPrimaryAction">
            {{ auth.user ? '我的订单' : '登录后下单' }}
          </el-button>
        </div>
        <div class="hero-points">
          <span><el-icon><CircleCheck /></el-icon> 现做出餐</span>
          <span><el-icon><CircleCheck /></el-icon> 酱汁分装</span>
          <span><el-icon><CircleCheck /></el-icon> 在线支付</span>
        </div>
      </div>

      <div class="hero-visual">
        <div class="hero-image main">
          <img src="/products/quinoa-bowl.svg" alt="香煎鸡胸藜麦碗" />
        </div>
        <div class="hero-image side">
          <img src="/products/jasmine-tea.svg" alt="冷萃茉莉茶" />
        </div>
        <div class="floating-note">
          <div class="floating-top">
            <span>今日在售</span>
            <RouterLink :to="menuPath" class="floating-pill">今日限量</RouterLink>
          </div>
          <strong class="tabular-nums">{{ products.length || 8 }} 款</strong>
          <small>小份现做 · 适合一人食</small>
        </div>
      </div>
    </section>

    <section class="spotlight-band">
      <RouterLink :to="menuPath" class="spotlight-card">
        <div class="spotlight-icon menu">
          <el-icon :size="22"><Dish /></el-icon>
        </div>
        <div class="spotlight-copy">
          <span class="spotlight-tag">DAILY KITCHEN</span>
          <h3>今日现做菜单直达</h3>
          <p>
            {{
              dailyMenu?.published && dailyMenu.items.length
                ? `今日上线 ${dailyMenu.items.length} 道现烹餐食，按时段出餐、售完即止`
                : '每日甄选时蔬与优质蛋白，当天现做新鲜直出'
            }}
          </p>
        </div>
        <el-icon class="spotlight-arrow"><ArrowRight /></el-icon>
      </RouterLink>

      <RouterLink :to="planPath" class="spotlight-card">
        <div class="spotlight-icon ai">
          <el-icon :size="22"><MagicStick /></el-icon>
        </div>
        <div class="spotlight-copy">
          <span class="spotlight-tag">AI NUTRITIONIST</span>
          <h3>AI 营养师智能配餐</h3>
          <p>结合身高体重与健康目标，智能生成本周轻食搭配并按周订阅自提</p>
        </div>
        <el-icon class="spotlight-arrow"><ArrowRight /></el-icon>
      </RouterLink>
    </section>

    <section v-if="dailyMenu?.published && dailyMenu.items.length" class="daily-section">
      <div class="section-heading">
        <div>
          <p class="eyebrow">TODAY'S MENU</p>
          <h2>今日限量菜单</h2>
        </div>
        <RouterLink :to="menuPath" class="text-link">查看今日菜单 <el-icon><ArrowRight /></el-icon></RouterLink>
      </div>
      <p class="daily-note">
        {{ dailyMenu.pickupNote || '每日限量 · 售完即止' }}
        <span v-if="menuCutoffPassed"> · 今日已截单</span>
      </p>
      <div class="daily-grid">
        <DailyMenuCard
          v-for="item in dailyMenu.items.slice(0, 4)"
          :key="item.spuId"
          :item="item"
          :cutoff-passed="menuCutoffPassed"
          :shop-id="shopId"
        />
      </div>
    </section>

    <section class="plan-cta">
      <div class="plan-cta-copy">
        <p class="eyebrow">NUTRITION SUBSCRIPTION</p>
        <h2>按目标，订一周午餐</h2>
        <p>
          减脂、增肌、控糖、均衡——按你的健康档案和过敏原，从本店菜单自动排 7 天。
          选中的星期每周重复，到店自提。
        </p>
        <div class="plan-goals">
          <span>减脂 · 低卡高蛋白</span>
          <span>增肌 · 蛋白优先</span>
          <span>控糖 · 低碳水</span>
          <span>均衡 · 营养平衡</span>
        </div>
      </div>
      <RouterLink :to="planPath" class="plan-cta-link">
        生成我的营养菜单
        <el-icon><ArrowRight /></el-icon>
      </RouterLink>
    </section>

    <section class="category-section">
      <div class="section-heading">
        <div>
          <p class="eyebrow">EXPLORE</p>
          <h2>今天想吃点什么</h2>
        </div>
        <RouterLink :to="productsPath" class="text-link">全部商品 <el-icon><ArrowRight /></el-icon></RouterLink>
      </div>
      <div class="category-list">
        <button
          v-for="category in categories"
          :key="category.id"
          type="button"
          class="category-chip"
          @click="goCategory(category.id)"
        >
          {{ category.name }}
          <span>→</span>
        </button>
      </div>
    </section>

    <section class="product-section">
      <div class="section-heading">
        <div>
          <p class="eyebrow">FRESH PICKS</p>
          <h2>本店推荐</h2>
        </div>
        <RouterLink :to="productsPath" class="text-link">查看全部 <el-icon><ArrowRight /></el-icon></RouterLink>
      </div>
      <div class="product-grid">
        <ProductCard v-for="product in products" :key="product.id" :product="product" />
      </div>
      <div v-if="!loading && products.length === 0" class="empty-state">
        <p>商品还在准备中，稍后再来看看。</p>
      </div>
    </section>

    <section class="promise-strip">
      <div>
        <strong class="tabular-nums">01</strong>
        <span>每日新鲜现做 · 当日食材现烹</span>
      </div>
      <div>
        <strong class="tabular-nums">02</strong>
        <span>热量营养透明 · 精准标注宏量营养</span>
      </div>
      <div>
        <strong class="tabular-nums">03</strong>
        <span>预约自提免排队 · 按时段新鲜出餐</span>
      </div>
      <div>
        <strong class="tabular-nums">04</strong>
        <span>品质售后保障 · 餐品问题极速响应</span>
      </div>
    </section>
  </div>
</template>

<style scoped>
.home-page {
  display: flex;
  flex-direction: column;
  gap: 50px;
}

.hero {
  display: grid;
  grid-template-columns: 1.05fr 0.95fr;
  gap: 34px;
  align-items: stretch;
  min-height: 430px;
  padding: 48px;
  color: #f6f1e6;
  background:
    radial-gradient(circle at 86% 12%, rgba(232, 178, 122, 0.28), transparent 36%),
    linear-gradient(145deg, #133f35, #1b5748 58%, #164537);
  border-radius: 26px;
  box-shadow: var(--shadow-md);
  overflow: hidden;
}

.hero-copy {
  display: flex;
  flex-direction: column;
  justify-content: center;
  max-width: 560px;
}

.eyebrow {
  margin: 0 0 12px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.hero .eyebrow {
  color: #e8b27a;
}

.hero h1 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: clamp(40px, 5vw, 62px);
  line-height: 1.08;
  letter-spacing: -0.02em;
}

.hero-intro {
  max-width: 460px;
  margin: 20px 0 0;
  font-size: 15px;
  line-height: 1.9;
  color: rgba(246, 241, 230, 0.74);
}

.hero-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 30px;
}

.btn-icon {
  margin-left: 6px;
}

.hero-actions :deep(.el-button--primary) {
  color: #163f34;
  background: #f0c894;
  border-color: #f0c894;
}

.hero-actions :deep(.el-button--primary:hover) {
  background: #f6d9b2;
  border-color: #f6d9b2;
}

.hero-actions :deep(.el-button.is-plain) {
  color: #f6f1e6;
  background: transparent;
  border-color: rgba(246, 241, 230, 0.34);
}

.hero-actions :deep(.el-button.is-plain:hover) {
  color: #fffaf0;
  background: rgba(246, 241, 230, 0.1);
  border-color: rgba(246, 241, 230, 0.6);
}

.hero-points {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  margin-top: 26px;
  font-size: 12px;
  color: rgba(246, 241, 230, 0.72);
}

.hero-points span {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.hero-visual {
  position: relative;
  min-height: 330px;
}

.hero-image {
  position: absolute;
  overflow: hidden;
  background: #e8e1d3;
  border-radius: 20px;
  box-shadow: 0 22px 46px rgba(10, 30, 24, 0.25);
}

.hero-image img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.hero-image.main {
  inset: 0 0 34px 12%;
}

.hero-image.side {
  right: -4%;
  bottom: -2%;
  width: 42%;
  aspect-ratio: 4 / 3;
  border: 5px solid rgba(246, 241, 230, 0.16);
}

.floating-note {
  position: absolute;
  left: 0;
  bottom: 6%;
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 190px;
  padding: 16px 18px;
  color: #fbf9f2;
  background: rgba(21, 56, 47, 0.72);
  border: 1px solid rgba(255, 255, 255, 0.22);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-md);
  backdrop-filter: blur(14px);
  -webkit-backdrop-filter: blur(14px);
}

.floating-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.floating-note span {
  font-size: 11px;
  letter-spacing: 0.08em;
  color: rgba(246, 241, 230, 0.78);
}

.floating-pill {
  padding: 2px 8px;
  font-size: 11px;
  font-weight: 600;
  color: #154d40;
  background: #f0c894;
  border-radius: var(--radius-pill);
}

.floating-note strong {
  font-size: 26px;
  line-height: 1.1;
  letter-spacing: -0.02em;
  color: #ffffff;
}

.floating-note small {
  font-size: 12px;
  color: rgba(246, 241, 230, 0.74);
}

.spotlight-band {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  padding: 20px;
  background: var(--surface-tint);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: 22px;
}

.spotlight-card {
  display: grid;
  grid-template-columns: 48px minmax(0, 1fr) 20px;
  gap: 14px;
  align-items: center;
  padding: 18px 20px;
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-xs);
  transition:
    transform 0.24s var(--ease-out),
    box-shadow 0.24s var(--ease-out),
    border-color 0.24s var(--ease-out);
}

.spotlight-card:hover {
  transform: translateY(-2px);
  border-color: rgba(31, 111, 92, 0.26);
  box-shadow: var(--shadow-sm);
}

.spotlight-icon {
  display: grid;
  place-items: center;
  width: 48px;
  height: 48px;
  border-radius: 14px;
}

.spotlight-icon.menu {
  color: var(--brand-deep);
  background: #e8f3ee;
}

.spotlight-icon.ai {
  color: #b45b25;
  background: #fdf1e7;
}

.spotlight-copy {
  min-width: 0;
}

.spotlight-tag {
  display: block;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.14em;
  color: var(--accent);
}

.spotlight-copy h3 {
  margin: 4px 0 0;
  font-size: 16px;
  font-weight: 650;
  color: var(--ink);
}

.spotlight-copy p {
  margin: 5px 0 0;
  font-size: 12px;
  line-height: 1.5;
  color: var(--muted);
}

.spotlight-arrow {
  color: var(--muted);
  transition: transform 0.24s var(--ease-out), color 0.24s var(--ease-out);
}

.spotlight-card:hover .spotlight-arrow {
  color: var(--brand);
  transform: translateX(3px);
}

.daily-section {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.daily-section .section-heading {
  margin-bottom: 0;
}

.daily-note {
  margin: 0;
  font-size: 12px;
  color: var(--muted);
}

.daily-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.section-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 20px;
}

.section-heading h2 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: 28px;
  letter-spacing: -0.02em;
}

.text-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: var(--brand);
}

.category-list {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.category-chip {
  display: inline-flex;
  align-items: center;
  gap: 14px;
  padding: 12px 18px;
  font-size: 13px;
  font-weight: 500;
  color: var(--ink);
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: var(--radius-pill);
  box-shadow: var(--shadow-xs);
  cursor: pointer;
  transition:
    border-color 0.22s var(--ease-out),
    transform 0.22s var(--ease-out),
    box-shadow 0.22s var(--ease-out),
    background 0.22s var(--ease-out);
}

.category-chip span {
  color: var(--accent);
}

.category-chip:hover {
  background: var(--surface-tint);
  border-color: var(--brand);
  box-shadow: var(--shadow-sm);
  transform: translateY(-2px);
}

.product-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.empty-state {
  padding: 36px;
  font-size: 13px;
  text-align: center;
  color: var(--muted);
  background: rgba(255, 255, 255, 0.5);
  border: 1px dashed var(--line);
  border-radius: 16px;
}

.promise-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.promise-strip div {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 20px;
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-xs);
}

.promise-strip strong {
  font-family: var(--mono);
  font-size: 12px;
  color: var(--accent);
}

.promise-strip span {
  font-size: 13px;
  font-weight: 500;
  line-height: 1.6;
  color: var(--ink);
}

.plan-cta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 28px;
  flex-wrap: wrap;
  padding: 30px 32px;
  background:
    radial-gradient(circle at 90% 10%, rgba(232, 178, 122, 0.2), transparent 36%),
    var(--surface-tint);
  border: 1px solid rgba(21, 77, 64, 0.12);
  border-radius: 22px;
  box-shadow: var(--shadow-xs);
}

.plan-cta-copy {
  max-width: 680px;
}

.plan-cta h2 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: clamp(26px, 3vw, 34px);
  letter-spacing: -0.02em;
}

.plan-cta-copy > p:not(.eyebrow) {
  max-width: 620px;
  margin: 10px 0 0;
  font-size: 13px;
  line-height: 1.8;
  color: var(--muted);
}

.plan-goals {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 14px;
}

.plan-goals span {
  padding: 4px 10px;
  font-size: 11px;
  color: var(--brand);
  background: #fffdf8;
  border: 1px solid #cfe2dc;
  border-radius: 999px;
}

.plan-cta-link {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 12px 18px;
  font-size: 13px;
  font-weight: 600;
  color: #f6f1e6;
  white-space: nowrap;
  background: var(--brand);
  border-radius: 999px;
  box-shadow: 0 10px 24px rgba(31, 111, 92, 0.18);
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}

.plan-cta-link:hover {
  transform: translateY(-1px);
  box-shadow: 0 14px 28px rgba(31, 111, 92, 0.24);
}

@media (max-width: 720px) {
  .plan-cta {
    padding: 22px;
  }

  .plan-cta-link {
    width: 100%;
    justify-content: center;
  }
}

@media (max-width: 1000px) {
  .hero {
    grid-template-columns: 1fr;
  }

  .hero-visual {
    min-height: 280px;
  }

  .product-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .daily-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .promise-strip {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 760px) {
  .home-page {
    gap: 36px;
  }

  .spotlight-band {
    grid-template-columns: 1fr;
    padding: 14px;
  }

  .hero {
    min-height: auto;
    padding: 24px;
    border-radius: 18px;
  }

  .hero-visual {
    display: none;
  }

  .hero-copy h1 {
    font-size: 34px;
  }

  .hero-actions {
    flex-wrap: wrap;
  }

  .hero-actions :deep(.el-button) {
    flex: 1 1 140px;
    margin-left: 0;
  }

  .product-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
  }

  .daily-grid {
    display: flex;
    gap: 12px;
    overflow-x: auto;
    padding: 2px 2px 8px;
    scroll-snap-type: x mandatory;
    scrollbar-width: none;
  }

  .daily-grid::-webkit-scrollbar {
    display: none;
  }

  .daily-grid > * {
    flex: 0 0 82%;
    scroll-snap-align: start;
  }

  .category-list {
    flex-wrap: nowrap;
    overflow-x: auto;
    padding-bottom: 6px;
  }

  .category-list::-webkit-scrollbar {
    display: none;
  }

  .category-chip {
    flex: 0 0 auto;
  }
}

@media (max-width: 480px) {
  .product-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .daily-grid > * {
    flex-basis: 86%;
  }

  .section-heading h2 {
    font-size: 21px;
  }

  .section-heading .text-link {
    font-size: 11px;
  }
}
</style>
