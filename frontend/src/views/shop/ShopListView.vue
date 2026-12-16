<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ArrowRight, Search, Shop } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import ProductCard from '../../components/ProductCard.vue'
import { fetchShops, searchAllProducts } from '../../api/catalog'
import type { ProductSummary, ShopInfo } from '../../types'
import { shopPath } from '../../utils/shopRoute'

const route = useRoute()
const router = useRouter()

const shops = ref<ShopInfo[]>([])
const loading = ref(false)

const searchKeyword = computed(() =>
  typeof route.query.keyword === 'string' ? route.query.keyword.trim() : '',
)
const keywordInput = ref(searchKeyword.value)
const searchResults = ref<ProductSummary[]>([])
const searchTotal = ref(0)
const searchPage = ref(1)
const searchLoading = ref(false)
const SEARCH_PAGE_SIZE = 9

onMounted(() => {
  load()
  if (searchKeyword.value) {
    loadSearch(1)
  }
})

watch(searchKeyword, (next) => {
  keywordInput.value = next
  if (next) {
    loadSearch(1)
  } else {
    searchResults.value = []
    searchTotal.value = 0
  }
})

async function load() {
  loading.value = true
  try {
    shops.value = await fetchShops()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '店铺加载失败')
  } finally {
    loading.value = false
  }
}

async function loadSearch(page: number) {
  if (!searchKeyword.value) return
  searchLoading.value = true
  searchPage.value = page
  try {
    const result = await searchAllProducts({
      keyword: searchKeyword.value,
      page,
      size: SEARCH_PAGE_SIZE,
    })
    searchResults.value = result.items
    searchTotal.value = result.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '跨店搜索失败')
  } finally {
    searchLoading.value = false
  }
}

function submitInlineSearch() {
  const q = keywordInput.value.trim()
  router.push({ name: 'shop-list', query: q ? { keyword: q } : {} })
}

function clearSearch() {
  keywordInput.value = ''
  router.push({ name: 'shop-list', query: {} })
}
</script>

<template>
  <div class="shop-list-page">
    <header class="page-heading">
      <div>
        <p class="eyebrow">MARKETPLACE</p>
        <h1>逛一逛今天的店铺</h1>
        <p class="heading-sub">每家店独立经营，选一家开始点餐；也可以直接跨店搜索想吃的轻食菜品。</p>
      </div>
      <div class="inline-search">
        <el-input
          v-model="keywordInput"
          placeholder="跨店搜鸡胸、三文鱼、低卡或店名…"
          clearable
          @keyup.enter="submitInlineSearch"
          @clear="clearSearch"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button type="primary" @click="submitInlineSearch">搜全站</el-button>
      </div>
    </header>

    <section v-if="searchKeyword" class="search-section">
      <div class="search-head">
        <div>
          <p class="eyebrow dark">CROSS-SHOP SEARCH</p>
          <h2>
            全站搜索「{{ searchKeyword }}」
            <small class="tabular-nums">共 {{ searchTotal }} 道匹配菜品</small>
          </h2>
        </div>
        <el-button text @click="clearSearch">清除搜索</el-button>
      </div>

      <div v-if="searchLoading && searchResults.length === 0" class="product-grid">
        <div v-for="n in 3" :key="n" class="shop-skeleton-card">
          <el-skeleton animated :rows="4" />
        </div>
      </div>
      <div v-else-if="searchResults.length > 0" class="product-grid">
        <ProductCard
          v-for="product in searchResults"
          :key="product.id"
          :product="product"
          show-shop-badge
        />
      </div>
      <div v-else class="empty-panel">
        <el-empty :description="`全站暂未找到与「${searchKeyword}」相关的在售菜品`">
          <el-button type="primary" plain @click="clearSearch">返回店铺列表</el-button>
        </el-empty>
      </div>

      <div v-if="searchTotal > SEARCH_PAGE_SIZE" class="pagination">
        <el-pagination
          background
          layout="prev, pager, next"
          :page-size="SEARCH_PAGE_SIZE"
          :total="searchTotal"
          :current-page="searchPage"
          @current-change="loadSearch"
        />
      </div>
    </section>

    <div v-if="loading && shops.length === 0" class="shop-grid">
      <div v-for="n in 3" :key="n" class="shop-skeleton-card">
        <el-skeleton animated>
          <template #template>
            <div style="display: flex; gap: 14px; align-items: flex-start">
              <el-skeleton-item variant="rect" style="width: 48px; height: 48px; border-radius: 14px" />
              <div style="flex: 1">
                <el-skeleton-item variant="h3" style="width: 55%" />
                <el-skeleton-item variant="text" style="margin-top: 12px" />
                <el-skeleton-item variant="text" style="width: 70%; margin-top: 6px" />
              </div>
            </div>
          </template>
        </el-skeleton>
      </div>
    </div>

    <div v-else-if="!loading && shops.length === 0" class="empty-panel">
      <el-empty description="暂时没有营业中的店铺">
        <el-button type="primary" plain @click="load">重新加载</el-button>
      </el-empty>
    </div>

    <div v-else class="shop-grid">
      <RouterLink
        v-for="shop in shops"
        :key="shop.id"
        :to="shopPath(shop.id)"
        class="shop-card"
      >
        <div class="shop-mark">
          <el-icon :size="24"><Shop /></el-icon>
        </div>
        <div class="shop-body">
          <div class="shop-title">
            <h2>{{ shop.name }}</h2>
            <span class="shop-status">营业中</span>
          </div>
          <p>{{ shop.intro || '欢迎进店看看今日供应。' }}</p>
          <span class="shop-contact">{{ shop.contact || '到店自提' }}</span>
        </div>
        <el-icon class="shop-arrow"><ArrowRight /></el-icon>
      </RouterLink>
    </div>
  </div>
</template>

<style scoped>
.shop-list-page {
  display: flex;
  flex-direction: column;
  gap: 26px;
}

.page-heading {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  padding: 32px 34px;
  color: #f6f1e6;
  background:
    radial-gradient(circle at 88% 12%, rgba(232, 178, 122, 0.3), transparent 36%),
    linear-gradient(145deg, #133f35, #1b5748 58%, #164537);
  border-radius: 22px;
  box-shadow: var(--shadow-md);
}

.inline-search {
  display: flex;
  gap: 8px;
  width: min(100%, 360px);
}

.inline-search :deep(.el-input__wrapper) {
  background: rgba(255, 255, 255, 0.94);
  border-radius: var(--radius-pill);
}

.inline-search :deep(.el-button--primary) {
  color: #154d40;
  background: #f0c894;
  border-color: #f0c894;
  border-radius: var(--radius-pill);
}

.search-section {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 22px;
  background: var(--surface-tint);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: 20px;
}

.search-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 14px;
}

.eyebrow.dark {
  color: var(--accent);
}

.search-head h2 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: 22px;
}

.search-head small {
  margin-left: 8px;
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  color: var(--muted);
}

.product-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.pagination {
  display: flex;
  justify-content: center;
}

@media (max-width: 900px) {
  .product-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
  }
}

.eyebrow {
  margin: 0 0 10px;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: #e8b27a;
}

.page-heading h1 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: clamp(28px, 4vw, 44px);
  letter-spacing: -0.02em;
}

.heading-sub {
  margin: 12px 0 0;
  font-size: 14px;
  color: rgba(246, 241, 230, 0.78);
}

.shop-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(290px, 1fr));
  gap: 20px;
}

.shop-skeleton-card,
.empty-panel {
  padding: 24px;
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-xs);
}

.shop-card {
  display: grid;
  grid-template-columns: 48px minmax(0, 1fr) 24px;
  gap: 16px;
  align-items: start;
  padding: 24px;
  color: var(--ink);
  text-decoration: none;
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-xs);
  transition:
    transform 0.24s var(--ease-out),
    box-shadow 0.24s var(--ease-out),
    border-color 0.24s var(--ease-out);
}

.shop-card:hover {
  transform: translateY(-3px);
  border-color: rgba(31, 111, 92, 0.24);
  box-shadow: var(--shadow-hover);
}

.shop-mark {
  display: grid;
  width: 48px;
  height: 48px;
  place-items: center;
  color: #f6f1e6;
  background: var(--brand);
  border-radius: 14px;
}

.shop-body {
  min-width: 0;
}

.shop-title {
  display: flex;
  align-items: center;
  gap: 10px;
}

.shop-title h2 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: 19px;
  letter-spacing: -0.01em;
}

.shop-status {
  padding: 3px 9px;
  font-size: 11px;
  font-weight: 500;
  color: var(--brand-deep);
  background: #e8f3ee;
  border-radius: var(--radius-pill);
}

.shop-body p {
  margin: 10px 0 12px;
  font-size: 13px;
  line-height: 1.65;
  color: var(--muted);
}

.shop-contact {
  font-size: 12px;
  color: var(--muted);
}

.shop-arrow {
  margin-top: 12px;
  color: var(--muted);
  transition: transform 0.24s var(--ease-out), color 0.24s var(--ease-out);
}

.shop-card:hover .shop-arrow {
  color: var(--brand);
  transform: translateX(3px);
}

@media (max-width: 640px) {
  .page-heading {
    padding: 24px 22px;
  }

  .shop-grid {
    grid-template-columns: 1fr;
  }
}
</style>
