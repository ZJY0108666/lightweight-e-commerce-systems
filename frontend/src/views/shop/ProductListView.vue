<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Search } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import ProductCard from '../../components/ProductCard.vue'
import { fetchCategories, fetchProducts } from '../../api/catalog'
import type { Category, ProductSummary } from '../../types'

const route = useRoute()
const router = useRouter()

const categories = ref<Category[]>([])
const products = ref<ProductSummary[]>([])
const total = ref(0)
const loading = ref(false)

const PAGE_SIZE = 9

const keyword = computed(() => (typeof route.query.keyword === 'string' ? route.query.keyword : ''))
const categoryId = computed(() => {
  const raw = route.query.categoryId
  return typeof raw === 'string' && raw ? Number(raw) : undefined
})
const sort = computed(() => (typeof route.query.sort === 'string' ? route.query.sort : 'newest'))
const page = computed(() => {
  const raw = route.query.page
  const parsed = typeof raw === 'string' ? Number(raw) : 1
  return Number.isFinite(parsed) && parsed > 0 ? parsed : 1
})

onMounted(async () => {
  try {
    categories.value = await fetchCategories()
  } catch {
    // 分类加载失败不阻塞商品列表
  }
  await load()
})

watch(
  () => [route.query.keyword, route.query.categoryId, route.query.sort, route.query.page],
  () => {
    load()
  },
)

async function load() {
  loading.value = true
  try {
    const result = await fetchProducts({
      keyword: keyword.value || undefined,
      categoryId: categoryId.value,
      sort: sort.value,
      page: page.value,
      size: PAGE_SIZE,
    })
    products.value = result.items
    total.value = result.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '商品加载失败')
  } finally {
    loading.value = false
  }
}

function updateQuery(patch: Record<string, string | undefined>) {
  const query: Record<string, string> = {}
  const merged = { ...route.query, ...patch }
  Object.entries(merged).forEach(([key, value]) => {
    if (typeof value === 'string' && value !== '') {
      query[key] = value
    }
  })
  router.push({ name: 'shop-products', query })
}

function selectCategory(id?: number) {
  updateQuery({
    categoryId: id ? String(id) : undefined,
    page: undefined,
  })
}

function changeSort(value: string) {
  updateQuery({ sort: value, page: undefined })
}

function changePage(nextPage: number) {
  updateQuery({ page: String(nextPage) })
}

function clearKeyword() {
  updateQuery({ keyword: undefined, page: undefined })
}
</script>

<template>
  <div class="list-page">
    <header class="page-heading">
      <div>
        <p class="eyebrow">MENU</p>
        <h1>{{ keyword ? `搜索：${keyword}` : '全部商品' }}</h1>
        <p class="heading-sub">
          {{ total }} 款商品 · 单商家演示店铺 · 下单后模拟支付
        </p>
      </div>
      <div class="sort-box">
        <span>排序</span>
        <el-select :model-value="sort" style="width: 132px" @change="changeSort">
          <el-option label="最新上架" value="newest" />
          <el-option label="价格从低到高" value="priceAsc" />
          <el-option label="价格从高到低" value="priceDesc" />
        </el-select>
      </div>
    </header>

    <div class="toolbar">
      <div class="category-list">
        <button
          type="button"
          class="category-chip"
          :class="{ active: !categoryId }"
          @click="selectCategory(undefined)"
        >
          全部
        </button>
        <button
          v-for="category in categories"
          :key="category.id"
          type="button"
          class="category-chip"
          :class="{ active: categoryId === category.id }"
          @click="selectCategory(category.id)"
        >
          {{ category.name }}
        </button>
      </div>

      <div v-if="keyword" class="keyword-chip">
        <el-icon><Search /></el-icon>
        {{ keyword }}
        <button type="button" @click="clearKeyword">×</button>
      </div>
    </div>

    <div v-loading="loading" class="result-area">
      <div v-if="products.length > 0" class="product-grid">
        <ProductCard v-for="product in products" :key="product.id" :product="product" />
      </div>
      <el-empty v-else-if="!loading" description="没有找到符合条件的商品">
        <el-button type="primary" plain @click="clearKeyword">清除筛选</el-button>
      </el-empty>
    </div>

    <div v-if="total > PAGE_SIZE" class="pagination">
      <el-pagination
        background
        layout="prev, pager, next"
        :page-size="PAGE_SIZE"
        :total="total"
        :current-page="page"
        @current-change="changePage"
      />
    </div>
  </div>
</template>

<style scoped>
.list-page {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.page-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
}

.eyebrow {
  margin: 0 0 10px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.page-heading h1 {
  margin: 0;
  font-size: clamp(30px, 4vw, 44px);
  letter-spacing: -0.03em;
}

.heading-sub {
  margin: 12px 0 0;
  font-size: 13px;
  color: var(--muted);
}

.sort-box {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 12px;
  color: var(--muted);
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  padding: 16px 0;
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}

.category-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.category-chip {
  padding: 8px 14px;
  font: inherit;
  font-size: 12px;
  color: var(--muted);
  background: transparent;
  border: 1px solid var(--line);
  border-radius: 999px;
  cursor: pointer;
  transition: all 0.18s ease;
}

.category-chip:hover,
.category-chip.active {
  color: #f6f1e6;
  background: var(--brand);
  border-color: var(--brand);
}

.keyword-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex: 0 0 auto;
  padding: 7px 11px;
  font-size: 12px;
  color: var(--brand);
  background: #e8f1ee;
  border-radius: 999px;
}

.keyword-chip button {
  padding: 0;
  font: inherit;
  color: var(--brand);
  background: transparent;
  border: 0;
  cursor: pointer;
}

.result-area {
  min-height: 260px;
}

.product-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.pagination {
  display: flex;
  justify-content: center;
  padding-top: 12px;
}

@media (max-width: 900px) {
  .page-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .product-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .toolbar {
    align-items: flex-start;
    flex-direction: column;
  }
}

@media (max-width: 520px) {
  .product-grid {
    grid-template-columns: 1fr;
  }
}
</style>
