<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import {
  createAdminCategory,
  fetchAdminCategories,
  fetchAdminProducts,
  forceOffProduct,
  restoreProduct,
  updateAdminCategory,
} from '../../api/admin'
import type { AdminCategory, AdminProduct, SpuStatus } from '../../types'
import { formatDateTime, formatPrice } from '../../utils/format'

type TabKey = 'categories' | 'products'

const activeTab = ref<TabKey>('categories')

const categories = ref<AdminCategory[]>([])
const categoriesLoading = ref(false)
const categoryDialogVisible = ref(false)
const categorySaving = ref(false)
const editingCategory = ref<AdminCategory | null>(null)
const categoryForm = reactive({ name: '', sortOrder: 0, active: true })

const productStatus = ref<SpuStatus | ''>('')
const keyword = ref('')
const page = ref(1)
const total = ref(0)
const products = ref<AdminProduct[]>([])
const productsLoading = ref(false)
const PAGE_SIZE = 10

onMounted(() => {
  loadCategories()
  loadProducts()
})

watch(productStatus, () => {
  page.value = 1
  loadProducts()
})

async function loadCategories() {
  categoriesLoading.value = true
  try {
    categories.value = await fetchAdminCategories()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '分类加载失败')
  } finally {
    categoriesLoading.value = false
  }
}

function openCategoryDialog(category: AdminCategory | null) {
  editingCategory.value = category
  categoryForm.name = category?.name ?? ''
  categoryForm.sortOrder = category?.sortOrder ?? 0
  categoryForm.active = category?.active ?? true
  categoryDialogVisible.value = true
}

async function saveCategory() {
  if (!categoryForm.name.trim()) {
    ElMessage.warning('分类名称不能为空')
    return
  }
  categorySaving.value = true
  try {
    if (editingCategory.value) {
      await updateAdminCategory(editingCategory.value.id, {
        name: categoryForm.name.trim(),
        sortOrder: categoryForm.sortOrder,
        active: categoryForm.active,
      })
      ElMessage.success('分类已更新')
    } else {
      await createAdminCategory({
        name: categoryForm.name.trim(),
        sortOrder: categoryForm.sortOrder,
        active: categoryForm.active,
      })
      ElMessage.success('分类已新增')
    }
    categoryDialogVisible.value = false
    await loadCategories()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '保存失败')
  } finally {
    categorySaving.value = false
  }
}

async function loadProducts() {
  productsLoading.value = true
  try {
    const result = await fetchAdminProducts({
      status: productStatus.value,
      keyword: keyword.value.trim(),
      page: page.value,
      size: PAGE_SIZE,
    })
    products.value = result.items
    total.value = result.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '商品加载失败')
  } finally {
    productsLoading.value = false
  }
}

function searchProducts() {
  page.value = 1
  loadProducts()
}

function changePage(next: number) {
  page.value = next
  loadProducts()
}

function productStatusTag(value: SpuStatus): 'success' | 'info' | 'danger' {
  if (value === 'ON_SALE') return 'success'
  if (value === 'FORCED_OFF') return 'danger'
  return 'info'
}

async function forceOff(product: AdminProduct) {
  try {
    const { value } = await ElMessageBox.prompt(
      `将强制下架「${product.title}」，强制期间商家不能自行上架。请填写原因：`,
      '强制下架商品',
      {
        inputType: 'textarea',
        inputValidator: (input: string) => (input && input.trim() ? true : '原因不能为空'),
        confirmButtonText: '确认下架',
        cancelButtonText: '取消',
      },
    )
    await forceOffProduct(product.id, value.trim())
    ElMessage.success('商品已强制下架')
    await loadProducts()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close' && error instanceof Error) {
      ElMessage.error(error.message)
    }
  }
}

async function restore(product: AdminProduct) {
  try {
    const { value } = await ElMessageBox.prompt(
      `解除「${product.title}」的平台强制下架，将恢复商家原上架状态。请填写原因：`,
      '恢复商品',
      {
        inputType: 'textarea',
        inputValidator: (input: string) => (input && input.trim() ? true : '原因不能为空'),
        confirmButtonText: '确认恢复',
        cancelButtonText: '取消',
      },
    )
    await restoreProduct(product.id, value.trim())
    ElMessage.success('商品强制下架已解除')
    await loadProducts()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close' && error instanceof Error) {
      ElMessage.error(error.message)
    }
  }
}
</script>

<template>
  <div class="catalog-page">
    <header class="page-heading">
      <div>
        <p class="eyebrow">CATALOG GOVERNANCE</p>
        <h1>分类与商品监管</h1>
        <p class="heading-sub">维护一级分类；管理员可强制下架违规商品并恢复，商家强制期间不能自行上架。</p>
      </div>
    </header>

    <div class="tab-bar">
      <button
        type="button"
        :class="{ active: activeTab === 'categories' }"
        @click="activeTab = 'categories'"
      >
        一级分类
      </button>
      <button
        type="button"
        :class="{ active: activeTab === 'products' }"
        @click="activeTab = 'products'"
      >
        商品监管
      </button>
    </div>

    <section v-if="activeTab === 'categories'" class="panel" v-loading="categoriesLoading">
      <div class="panel-heading">
        <div>
          <p class="eyebrow">CATEGORIES</p>
          <h2>一级分类</h2>
        </div>
        <el-button type="primary" plain @click="openCategoryDialog(null)">
          <el-icon><Plus /></el-icon>
          新增分类
        </el-button>
      </div>

      <el-table :data="categories" row-key="id">
        <el-table-column prop="name" label="分类名称" min-width="180" />
        <el-table-column prop="sortOrder" label="排序" width="90" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.active ? 'success' : 'info'" effect="plain">
              {{ row.statusLabel }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="productCount" label="商品数" width="90" />
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button text size="small" @click="openCategoryDialog(row as AdminCategory)">编辑</el-button>
          </template>
        </el-table-column>
      </el-table>
      <p class="panel-note">停用分类不影响历史订单；商家不能新建分类，也不能选择已停用分类创建新商品。</p>
    </section>

    <template v-else>
      <div class="toolbar">
        <div class="filter-row">
          <el-input
            v-model="keyword"
            placeholder="搜索商品标题或店铺"
            clearable
            @keyup.enter="searchProducts"
          >
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-select v-model="productStatus" placeholder="全部状态" style="width: 150px">
            <el-option label="全部状态" value="" />
            <el-option label="在售" value="ON_SALE" />
            <el-option label="已下架" value="OFF_SALE" />
            <el-option label="平台强制下架" value="FORCED_OFF" />
          </el-select>
          <el-button plain @click="searchProducts">查询</el-button>
        </div>
        <el-button text :loading="productsLoading" @click="loadProducts">
          <el-icon><Refresh /></el-icon>
          刷新
        </el-button>
      </div>

      <section class="panel" v-loading="productsLoading">
        <el-empty v-if="!productsLoading && products.length === 0" description="暂无商品" />
        <el-table v-else :data="products" row-key="id">
          <el-table-column label="商品" min-width="250">
            <template #default="{ row }">
              <div class="product-cell">
                <img :src="row.mainImage" :alt="row.title" />
                <div>
                  <strong>{{ row.title }}</strong>
                  <span>{{ row.shopName }} · {{ row.categoryName }}</span>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="150">
            <template #default="{ row }">
              <el-tag :type="productStatusTag(row.status)" effect="plain">{{ row.statusLabel }}</el-tag>
              <el-tooltip v-if="row.forceOffReason" :content="row.forceOffReason" placement="top">
                <span class="force-reason">原因</span>
              </el-tooltip>
            </template>
          </el-table-column>
          <el-table-column label="最低价" width="100">
            <template #default="{ row }">{{ formatPrice(row.minPriceCents) }}</template>
          </el-table-column>
          <el-table-column prop="totalStock" label="库存" width="80" />
          <el-table-column prop="skuCount" label="SKU" width="70" />
          <el-table-column label="创建时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="130" fixed="right">
            <template #default="{ row }">
              <el-button
                v-if="row.status !== 'FORCED_OFF'"
                text
                size="small"
                type="danger"
                @click="forceOff(row as AdminProduct)"
              >
                强制下架
              </el-button>
              <el-button v-else text size="small" type="primary" @click="restore(row as AdminProduct)">
                恢复商品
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
    </template>

    <el-dialog
      v-model="categoryDialogVisible"
      :title="editingCategory ? '编辑一级分类' : '新增一级分类'"
      width="440px"
      destroy-on-close
    >
      <el-form label-position="top">
        <el-form-item label="分类名称">
          <el-input v-model="categoryForm.name" maxlength="50" show-word-limit />
        </el-form-item>
        <el-form-item label="排序（越小越靠前）">
          <el-input-number v-model="categoryForm.sortOrder" :min="0" :max="999" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="categoryForm.active" active-text="启用" inactive-text="停用" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="categoryDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="categorySaving" @click="saveCategory">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.catalog-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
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

.tab-bar {
  display: flex;
  gap: 8px;
  padding: 14px 0;
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}

.tab-bar button {
  padding: 8px 16px;
  font: inherit;
  font-size: 12px;
  color: var(--muted);
  background: transparent;
  border: 1px solid var(--line);
  border-radius: 999px;
  cursor: pointer;
}

.tab-bar button:hover,
.tab-bar button.active {
  color: #f6f1e6;
  background: var(--brand);
  border-color: var(--brand);
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
}

.filter-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.filter-row .el-input {
  width: 240px;
}

.panel {
  padding: 20px;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.panel-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}

.panel-heading h2 {
  margin: 0;
  font-size: 20px;
}

.panel-note {
  margin: 16px 0 0;
  padding-top: 14px;
  font-size: 11px;
  color: var(--muted);
  border-top: 1px solid var(--line);
}

.product-cell {
  display: flex;
  align-items: center;
  gap: 12px;
}

.product-cell img {
  width: 60px;
  height: 48px;
  object-fit: cover;
  border-radius: 8px;
  background: #e8e1d3;
}

.product-cell div {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.product-cell strong {
  font-size: 13px;
}

.product-cell span {
  font-size: 10px;
  color: var(--muted);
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

@media (max-width: 680px) {
  .filter-row {
    width: 100%;
  }

  .filter-row .el-input {
    flex: 1;
    width: auto;
  }
}
</style>
