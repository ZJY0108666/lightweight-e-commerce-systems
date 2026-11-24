<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ArrowRight, CircleCheck } from '@element-plus/icons-vue'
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
          <span>今日供应</span>
          <strong>{{ products.length || 8 }} 款</strong>
          <small>小份现做 · 适合一人食</small>
        </div>
      </div>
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
        <strong>01</strong>
        <span>独立店铺经营</span>
      </div>
      <div>
        <strong>02</strong>
        <span>下单后在线支付</span>
      </div>
      <div>
        <strong>03</strong>
        <span>商家发货，消费者确认收货</span>
      </div>
      <div>
        <strong>04</strong>
        <span>支持售后与评价</span>
      </div>
    </section>
  </div>
</template>

<style scoped>
.home-page {
  display: flex;
  flex-direction: column;
  gap: 46px;
}

.hero {
  display: grid;
  grid-template-columns: 1.05fr 0.95fr;
  gap: 34px;
  align-items: stretch;
  min-height: 420px;
  padding: 44px;
  color: #f6f1e6;
  background:
    radial-gradient(circle at 86% 12%, rgba(232, 178, 122, 0.3), transparent 34%),
    linear-gradient(145deg, #133f35, #1b5748 58%, #164537);
  border-radius: 26px;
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
  font-size: clamp(42px, 5vw, 64px);
  line-height: 1.06;
  letter-spacing: -0.035em;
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
  gap: 4px;
  padding: 14px 18px;
  color: var(--ink);
  background: rgba(251, 250, 246, 0.94);
  border: 1px solid rgba(255, 255, 255, 0.5);
  border-radius: 14px;
  box-shadow: 0 18px 36px rgba(10, 30, 24, 0.2);
}

.floating-note span {
  font-size: 10px;
  letter-spacing: 0.12em;
  color: var(--muted);
}

.floating-note strong {
  font-size: 26px;
  letter-spacing: -0.03em;
}

.floating-note small {
  font-size: 10px;
  color: #9a9587;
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
  font-size: 26px;
  letter-spacing: -0.03em;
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
  padding: 12px 16px;
  font-size: 13px;
  color: var(--ink);
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 999px;
  cursor: pointer;
  transition: border-color 0.18s ease, transform 0.18s ease, background 0.18s ease;
}

.category-chip span {
  color: var(--accent);
}

.category-chip:hover {
  background: #f2f8f5;
  border-color: var(--brand);
  transform: translateY(-1px);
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
  gap: 1px;
  overflow: hidden;
  background: var(--line);
  border: 1px solid var(--line);
  border-radius: 16px;
}

.promise-strip div {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 18px;
  background: rgba(255, 255, 255, 0.68);
}

.promise-strip strong {
  font-family: var(--mono);
  font-size: 11px;
  color: var(--accent);
}

.promise-strip span {
  font-size: 12px;
  line-height: 1.6;
  color: var(--muted);
}

.plan-cta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 28px;
  flex-wrap: wrap;
  padding: 28px 30px;
  background:
    radial-gradient(circle at 90% 10%, rgba(232, 178, 122, 0.18), transparent 34%),
    linear-gradient(135deg, #edf3ec, #f8f3e7 70%);
  border: 1px solid #cfe2dc;
  border-radius: 22px;
}

.plan-cta-copy {
  max-width: 680px;
}

.plan-cta h2 {
  margin: 0;
  font-size: clamp(26px, 3vw, 36px);
  letter-spacing: -0.03em;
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
