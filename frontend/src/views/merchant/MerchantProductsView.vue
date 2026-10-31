<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import {
  fetchMerchantProducts,
  updateMerchantProductStatus,
} from '../../api/merchantCatalog'
import type { MerchantProductSummary, SpuStatus } from '../../types'
import { formatDateTime, formatPrice } from '../../utils/format'

const router = useRouter()

const status = ref<SpuStatus | ''>('')
const keyword = ref('')
const page = ref(1)
const total = ref(0)
const products = ref<MerchantProductSummary[]>([])
const loading = ref(false)
const PAGE_SIZE = 10

const statusOptions: Array<{ value: SpuStatus | ''; label: string }> = [
  { value: '', label: '全部' },
  { value: 'ON_SALE', label: '在售' },
  { value: 'OFF_SALE', label: '已下架' },
  { value: 'FORCED_OFF', label: '平台强制下架' },
]

onMounted(load)

watch(status, () => {
  page.value = 1
  load()
})

async function load() {
  loading.value = true
  try {
    const result = await fetchMerchantProducts({
      status: status.value,
      keyword: keyword.value.trim(),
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

function search() {
  page.value = 1
  load()
}

function changePage(next: number) {
  page.value = next
  load()
}

function statusTagType(value: SpuStatus): 'success' | 'info' | 'danger' {
  if (value === 'ON_SALE') return 'success'
  if (value === 'FORCED_OFF') return 'danger'
  return 'info'
}

async function toggleStatus(product: MerchantProductSummary) {
  if (product.status === 'FORCED_OFF') {
    ElMessage.warning('平台强制下架期间不能自行上架，请联系管理员')
    return
  }
  const nextStatus: 'ON_SALE' | 'OFF_SALE' =
    product.status === 'ON_SALE' ? 'OFF_SALE' : 'ON_SALE'
  const label = nextStatus === 'ON_SALE' ? '上架' : '下架'
  try {
    await ElMessageBox.confirm(`确定${label}「${product.title}」吗？`, `${label}商品`, {
      type: 'warning',
      confirmButtonText: label,
      cancelButtonText: '取消',
    })
    await updateMerchantProductStatus(product.id, nextStatus)
    ElMessage.success(`商品已${label}`)
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close' && error instanceof Error) {
      ElMessage.error(error.message)
    }
  }
}
</script>

<template>
  <div class="products-page">
    <header class="page-heading">
      <div>
        <p class="eyebrow">PRODUCT CATALOG</p>
        <h1>商品管理</h1>
        <p class="heading-sub">维护本店 SPU/SKU、价格、库存与上下架；平台强制下架期间不能自行上架。</p>
      </div>
      <el-button type="primary" @click="router.push({ name: 'merchant-product-new' })">
        <el-icon><Plus /></el-icon>
        新增商品
      </el-button>
    </header>

    <div class="toolbar">
      <div class="status-tabs">
        <button
          v-for="option in statusOptions"
          :key="option.value"
          type="button"
          class="status-chip"
          :class="{ active: status === option.value }"
          @click="status = option.value"
        >
          {{ option.label }}
        </button>
      </div>
      <div class="search-box">
        <el-input
          v-model="keyword"
          placeholder="搜索商品标题或副标题"
          clearable
          @keyup.enter="search"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button plain @click="search">搜索</el-button>
        <el-button text :loading="loading" aria-label="刷新" @click="load">
          <el-icon><Refresh /></el-icon>
        </el-button>
      </div>
    </div>

    <section class="panel" v-loading="loading">
      <el-empty v-if="!loading && products.length === 0" description="本店暂无商品">
        <el-button type="primary" plain @click="router.push({ name: 'merchant-product-new' })">
          新增第一个商品
        </el-button>
      </el-empty>

      <el-table v-else :data="products" row-key="id" class="product-table">
        <el-table-column label="商品" min-width="280">
          <template #default="{ row }">
            <div class="product-cell">
              <img :src="row.mainImage" :alt="row.title" />
              <div>
                <strong>{{ row.title }}</strong>
                <span>{{ row.subtitle || '—' }}</span>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="categoryName" label="分类" width="110" />
        <el-table-column label="状态" width="150">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" effect="plain">{{ row.statusLabel }}</el-tag>
            <el-tooltip v-if="row.forceOffReason" :content="row.forceOffReason" placement="top">
              <span class="force-reason">原因</span>
            </el-tooltip>
          </template>
        </el-table-column>
        <el-table-column label="最低价" width="110">
          <template #default="{ row }">{{ formatPrice(row.minPriceCents) }}</template>
        </el-table-column>
        <el-table-column label="库存" width="90">
          <template #default="{ row }">
            <span :class="{ 'stock-zero': row.totalStock <= 0 }">{{ row.totalStock }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="skuCount" label="SKU" width="70" />
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button
              text
              size="small"
              @click="router.push({ name: 'merchant-product-edit', params: { id: row.id } })"
            >
              编辑
            </el-button>
            <el-button
              text
              size="small"
              :type="row.status === 'ON_SALE' ? 'danger' : 'primary'"
              :disabled="row.status === 'FORCED_OFF'"
              @click="toggleStatus(row as MerchantProductSummary)"
            >
              {{ row.status === 'ON_SALE' ? '下架' : '上架' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>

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
    </section>
  </div>
</template>

<style scoped>
.products-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.page-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
}

.page-heading h1 {
  margin: 0;
  font-size: clamp(30px, 4vw, 44px);
  letter-spacing: -0.03em;
}

.eyebrow {
  margin: 0 0 9px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.heading-sub {
  margin: 12px 0 0;
  font-size: 13px;
  color: var(--muted);
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 14px;
  padding: 14px 0;
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}

.status-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.status-chip {
  padding: 8px 14px;
  font: inherit;
  font-size: 12px;
  color: var(--muted);
  background: transparent;
  border: 1px solid var(--line);
  border-radius: 999px;
  cursor: pointer;
}

.status-chip:hover,
.status-chip.active {
  color: #f6f1e6;
  background: var(--brand);
  border-color: var(--brand);
}

.search-box {
  display: flex;
  align-items: center;
  gap: 8px;
}

.search-box .el-input {
  width: 240px;
}

.panel {
  padding: 18px;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.product-cell {
  display: flex;
  align-items: center;
  gap: 12px;
}

.product-cell img {
  width: 62px;
  height: 50px;
  object-fit: cover;
  border-radius: 8px;
  background: #e8e1d3;
}

.product-cell div {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.product-cell strong {
  font-size: 13px;
}

.product-cell span {
  overflow: hidden;
  font-size: 11px;
  color: var(--muted);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.stock-zero {
  color: #b44935;
}

.force-reason {
  margin-left: 6px;
  font-size: 10px;
  color: #b44935;
  cursor: help;
}

.pagination {
  display: flex;
  justify-content: center;
  padding-top: 16px;
}

@media (max-width: 760px) {
  .page-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .search-box {
    width: 100%;
  }

  .search-box .el-input {
    flex: 1;
    width: auto;
  }
}
</style>
