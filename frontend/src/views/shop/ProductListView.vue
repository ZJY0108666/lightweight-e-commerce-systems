<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Filter, Search } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import ProductCard from '../../components/ProductCard.vue'
import { fetchCategories, fetchProducts } from '../../api/catalog'
import type { Category, ProductSummary } from '../../types'
import { dietOptions, goalOptions } from '../../utils/food'

const route = useRoute()
const router = useRouter()
const shopId = computed(() => String(route.params.shopId ?? ''))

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

function queryNumber(key: string): number | undefined {
  const raw = route.query[key]
  if (typeof raw !== 'string' || raw === '') return undefined
  const parsed = Number(raw)
  return Number.isFinite(parsed) && parsed >= 0 ? parsed : undefined
}

const priceMin = computed(() => queryNumber('minPrice'))
const priceMax = computed(() => queryNumber('maxPrice'))
const maxCalories = computed(() => queryNumber('maxCalories'))
const minProtein = computed(() => queryNumber('minProtein'))
const inStock = computed(() => route.query.inStock === '1')
const goal = computed(() => (typeof route.query.goal === 'string' ? route.query.goal : ''))
const dietTag = computed(() => (typeof route.query.dietTag === 'string' ? route.query.dietTag : ''))
const priceMinInput = ref<number | null | undefined>(priceMin.value)
const priceMaxInput = ref<number | null | undefined>(priceMax.value)
const filterDrawerVisible = ref(false)

const hasActiveFilters = computed(() =>
  Boolean(
    keyword.value ||
    categoryId.value !== undefined ||
    priceMin.value !== undefined ||
    priceMax.value !== undefined ||
    maxCalories.value !== undefined ||
    minProtein.value !== undefined ||
    inStock.value ||
    goal.value ||
    dietTag.value,
  ),
)

type QuickPresetKey = 'all' | 'lowCal' | 'highProtein' | 'fatLoss' | 'inStock'

const activeQuickPreset = computed<QuickPresetKey>(() => {
  if (maxCalories.value === 500 && !minProtein.value && !goal.value && !inStock.value) return 'lowCal'
  if (minProtein.value === 25 && !maxCalories.value && !goal.value && !inStock.value) return 'highProtein'
  if (goal.value === 'FAT_LOSS' && !maxCalories.value && !minProtein.value && !inStock.value) return 'fatLoss'
  if (inStock.value && !maxCalories.value && !minProtein.value && !goal.value) return 'inStock'
  if (!maxCalories.value && !minProtein.value && !goal.value && !inStock.value) return 'all'
  return 'all'
})

function selectQuickPreset(key: QuickPresetKey) {
  if (key === 'all') {
    updateQuery({
      maxCalories: undefined,
      minProtein: undefined,
      goal: undefined,
      inStock: undefined,
      page: undefined,
    })
  } else if (key === 'lowCal') {
    updateQuery({
      maxCalories: maxCalories.value === 500 ? undefined : '500',
      minProtein: undefined,
      goal: undefined,
      inStock: undefined,
      page: undefined,
    })
  } else if (key === 'highProtein') {
    updateQuery({
      maxCalories: undefined,
      minProtein: minProtein.value === 25 ? undefined : '25',
      goal: undefined,
      inStock: undefined,
      page: undefined,
    })
  } else if (key === 'fatLoss') {
    updateQuery({
      maxCalories: undefined,
      minProtein: undefined,
      goal: goal.value === 'FAT_LOSS' ? undefined : 'FAT_LOSS',
      inStock: undefined,
      page: undefined,
    })
  } else if (key === 'inStock') {
    updateQuery({
      maxCalories: undefined,
      minProtein: undefined,
      goal: undefined,
      inStock: inStock.value ? undefined : '1',
      page: undefined,
    })
  }
}

onMounted(async () => {
  try {
    categories.value = await fetchCategories()
  } catch {
    // 分类加载失败不阻塞商品列表
  }
  await load()
})

watch(
  () => [
    route.params.shopId,
    route.query.keyword,
    route.query.categoryId,
    route.query.sort,
    route.query.minPrice,
    route.query.maxPrice,
    route.query.maxCalories,
    route.query.minProtein,
    route.query.inStock,
    route.query.goal,
    route.query.dietTag,
    route.query.page,
  ],
  () => {
    priceMinInput.value = priceMin.value
    priceMaxInput.value = priceMax.value
    load()
  },
)

async function load() {
  loading.value = true
  products.value = []
  total.value = 0
  try {
    const result = await fetchProducts(shopId.value, {
      keyword: keyword.value || undefined,
      categoryId: categoryId.value,
      sort: sort.value,
      minPriceCents: priceMin.value === undefined ? undefined : Math.round(priceMin.value * 100),
      maxPriceCents: priceMax.value === undefined ? undefined : Math.round(priceMax.value * 100),
      maxCalories: maxCalories.value,
      minProteinGrams: minProtein.value,
      inStock: inStock.value || undefined,
      goal: goal.value || undefined,
      dietTag: dietTag.value || undefined,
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
  router.push({ name: 'shop-products', params: { shopId: shopId.value }, query })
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

function normalizePrice(value: number | null | undefined): number | undefined {
  return typeof value === 'number' && Number.isFinite(value) ? value : undefined
}

function applyPriceFilter(): boolean {
  const min = normalizePrice(priceMinInput.value)
  const max = normalizePrice(priceMaxInput.value)
  if (min !== undefined && max !== undefined && min > max) {
    ElMessage.warning('最低价不能高于最高价')
    return false
  }
  updateQuery({
    minPrice: min === undefined ? undefined : String(min),
    maxPrice: max === undefined ? undefined : String(max),
    page: undefined,
  })
  return true
}

function toggleInStock(value: string | number | boolean) {
  updateQuery({ inStock: value ? '1' : undefined, page: undefined })
}

function changeGoal(value: string) {
  updateQuery({ goal: value || undefined, page: undefined })
}

function changeDietTag(value: string) {
  updateQuery({ dietTag: value || undefined, page: undefined })
}

function applyMobileFilters() {
  if (applyPriceFilter()) {
    filterDrawerVisible.value = false
  }
}

function resetMobileFilters() {
  clearFilters()
  filterDrawerVisible.value = false
}

function clearFilters() {
  priceMinInput.value = undefined
  priceMaxInput.value = undefined
  updateQuery({
    keyword: undefined,
    categoryId: undefined,
    minPrice: undefined,
    maxPrice: undefined,
    maxCalories: undefined,
    minProtein: undefined,
    inStock: undefined,
    goal: undefined,
    dietTag: undefined,
    page: undefined,
  })
}
</script>

<template>
  <div class="list-page">
    <header class="page-heading">
      <div>
        <p class="eyebrow">MENU</p>
        <h1>{{ keyword ? `搜索：${keyword}` : '全部商品' }}</h1>
        <p class="heading-sub">
          {{ total }} 款商品 · 多商家平台 · 按店结算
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

    <div class="quick-pills" aria-label="轻食快捷筛选">
      <button
        type="button"
        class="quick-pill"
        :class="{ active: activeQuickPreset === 'all' && !maxCalories && !minProtein && !goal && !inStock }"
        @click="selectQuickPreset('all')"
      >
        全部
      </button>
      <button
        type="button"
        class="quick-pill"
        :class="{ active: maxCalories === 500 }"
        @click="selectQuickPreset('lowCal')"
      >
        低卡 &lt; 500 kcal
      </button>
      <button
        type="button"
        class="quick-pill"
        :class="{ active: minProtein === 25 }"
        @click="selectQuickPreset('highProtein')"
      >
        高蛋白 ≥ 25g
      </button>
      <button
        type="button"
        class="quick-pill"
        :class="{ active: goal === 'FAT_LOSS' }"
        @click="selectQuickPreset('fatLoss')"
      >
        减脂优选
      </button>
      <button
        type="button"
        class="quick-pill"
        :class="{ active: inStock }"
        @click="selectQuickPreset('inStock')"
      >
        仅看有货
      </button>
    </div>

    <div class="mobile-filter-bar">
      <el-button plain @click="filterDrawerVisible = true">
        <el-icon><Filter /></el-icon>
        筛选
      </el-button>
      <el-button v-if="hasActiveFilters" text @click="clearFilters">清除筛选</el-button>
    </div>

    <div class="filter-row">
      <span class="filter-label">价格</span>
      <el-input-number
        v-model="priceMinInput"
        :min="0"
        :controls="false"
        placeholder="最低"
        style="width: 90px"
        @keyup.enter="applyPriceFilter"
      />
      <span class="filter-sep">—</span>
      <el-input-number
        v-model="priceMaxInput"
        :min="0"
        :controls="false"
        placeholder="最高"
        style="width: 90px"
        @keyup.enter="applyPriceFilter"
      />
      <span class="filter-unit">元</span>
      <el-button plain size="small" @click="applyPriceFilter">应用</el-button>
      <el-divider direction="vertical" />
      <el-checkbox :model-value="inStock" @change="toggleInStock">仅看有货</el-checkbox>
      <el-divider direction="vertical" />
      <el-select :model-value="goal" placeholder="目标" style="width: 110px" @change="changeGoal">
        <el-option label="全部目标" value="" />
        <el-option v-for="option in goalOptions" :key="option.value" :label="option.label" :value="option.value" />
      </el-select>
      <el-select :model-value="dietTag" placeholder="饮食" style="width: 120px" @change="changeDietTag">
        <el-option label="全部饮食" value="" />
        <el-option v-for="option in dietOptions" :key="option.value" :label="option.label" :value="option.value" />
      </el-select>
      <span class="filter-hint">价格按最低规格价筛选</span>
    </div>

    <div class="result-area">
      <div v-if="loading && products.length === 0" class="product-grid">
        <div v-for="n in 6" :key="n" class="product-skeleton-card">
          <el-skeleton animated>
            <template #template>
              <el-skeleton-item variant="image" style="width: 100%; aspect-ratio: 4 / 3; height: auto" />
              <div style="padding: 16px 17px 18px">
                <el-skeleton-item variant="h3" style="width: 65%" />
                <el-skeleton-item variant="text" style="margin-top: 10px" />
                <el-skeleton-item variant="text" style="width: 45%; margin-top: 12px" />
              </div>
            </template>
          </el-skeleton>
        </div>
      </div>
      <div v-else-if="products.length > 0" class="product-grid">
        <ProductCard v-for="product in products" :key="product.id" :product="product" />
      </div>
      <div v-else class="empty-panel">
        <el-empty :description="hasActiveFilters ? '没有找到符合条件的商品' : '这家店暂时还没有上架商品'">
          <el-button v-if="hasActiveFilters" type="primary" plain @click="clearFilters">清除筛选</el-button>
          <el-button v-else type="primary" plain @click="router.push('/shops')">逛逛其他店铺</el-button>
        </el-empty>
      </div>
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

    <el-drawer
      v-model="filterDrawerVisible"
      title="筛选商品"
      direction="btt"
      size="auto"
      class="mobile-filter-drawer"
    >
      <div class="drawer-filters">
        <div class="drawer-field">
          <span>价格（元）</span>
          <div class="drawer-price">
            <el-input-number v-model="priceMinInput" :min="0" :controls="false" placeholder="最低" />
            <span>—</span>
            <el-input-number v-model="priceMaxInput" :min="0" :controls="false" placeholder="最高" />
          </div>
          <small>按最低规格价筛选</small>
        </div>
        <div class="drawer-field">
          <span>适用目标</span>
          <el-select :model-value="goal" placeholder="全部目标" @change="changeGoal">
            <el-option label="全部目标" value="" />
            <el-option v-for="option in goalOptions" :key="option.value" :label="option.label" :value="option.value" />
          </el-select>
        </div>
        <div class="drawer-field">
          <span>饮食标签</span>
          <el-select :model-value="dietTag" placeholder="全部饮食" @change="changeDietTag">
            <el-option label="全部饮食" value="" />
            <el-option v-for="option in dietOptions" :key="option.value" :label="option.label" :value="option.value" />
          </el-select>
        </div>
        <el-checkbox :model-value="inStock" @change="toggleInStock">仅看有货</el-checkbox>
      </div>
      <template #footer>
        <div class="drawer-actions">
          <el-button @click="resetMobileFilters">重置</el-button>
          <el-button type="primary" @click="applyMobileFilters">应用筛选</el-button>
        </div>
      </template>
    </el-drawer>
  </div>
</template>

<style scoped>
.list-page {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.product-skeleton-card,
.empty-panel {
  overflow: hidden;
  background: rgba(255, 255, 255, 0.74);
  border: 1px solid var(--line);
  border-radius: 16px;
}

.empty-panel {
  padding: 28px 18px;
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
  font-family: var(--font-serif);
  font-size: clamp(30px, 4vw, 42px);
  letter-spacing: -0.02em;
}

.quick-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.quick-pill {
  padding: 7px 14px;
  font: inherit;
  font-size: 12px;
  font-weight: 500;
  color: var(--brand-deep);
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.14);
  border-radius: var(--radius-pill);
  box-shadow: var(--shadow-xs);
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
}

.quick-pill:hover {
  border-color: var(--brand);
  background: var(--surface-tint);
}

.quick-pill.active {
  color: #fffaf0;
  background: var(--brand);
  border-color: var(--brand);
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

.filter-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  padding: 10px 0;
  font-size: 12px;
  color: var(--muted);
}

.filter-label {
  font-weight: 600;
  color: var(--ink);
}

.filter-unit,
.filter-sep {
  font-size: 12px;
  color: var(--muted);
}

.filter-hint {
  margin-left: auto;
  font-size: 11px;
  color: #9a9587;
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

.mobile-filter-bar {
  display: none;
}

@media (max-width: 900px) {
  .page-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .product-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
  }

  .toolbar {
    align-items: flex-start;
    flex-direction: column;
  }
}

@media (max-width: 720px) {
  .mobile-filter-bar {
    display: flex;
    align-items: center;
    gap: 8px;
  }

  .filter-row {
    display: none;
  }

  .category-list {
    flex-wrap: nowrap;
    width: 100%;
    overflow-x: auto;
    padding-bottom: 4px;
    scrollbar-width: none;
  }

  .category-list::-webkit-scrollbar {
    display: none;
  }

  .category-chip {
    flex: 0 0 auto;
  }
}

.drawer-filters {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding-bottom: 4px;
}

.drawer-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 12px;
  color: var(--muted);
}

.drawer-field small {
  font-size: 10px;
  color: #9a9587;
}

.drawer-price {
  display: flex;
  align-items: center;
  gap: 8px;
}

.drawer-price :deep(.el-input-number) {
  flex: 1;
}

.drawer-actions {
  display: flex;
  gap: 8px;
}

.drawer-actions :deep(.el-button) {
  flex: 1;
}

@media (max-width: 520px) {
  .product-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .sort-box {
    width: 100%;
    justify-content: space-between;
  }
}
</style>
