<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import {
  adjustSkuStock,
  fetchMerchantInventory,
  fetchStockLogs,
} from '../../api/merchantCatalog'
import type { MerchantInventoryItem, StockLog } from '../../types'
import { formatDateTime, formatPrice } from '../../utils/format'

const keyword = ref('')
const stockState = ref<'' | 'LOW' | 'OUT'>('')
const page = ref(1)
const total = ref(0)
const items = ref<MerchantInventoryItem[]>([])
const loading = ref(false)
const PAGE_SIZE = 20

const logs = ref<StockLog[]>([])
const logsLoading = ref(false)

const dialogVisible = ref(false)
const adjusting = ref(false)
const current = ref<MerchantInventoryItem | null>(null)
const adjustForm = reactive({ stock: 0, reason: '' })

onMounted(() => {
  load()
  loadLogs()
})

async function load() {
  loading.value = true
  try {
    const result = await fetchMerchantInventory({
      keyword: keyword.value.trim(),
      stockState: stockState.value || undefined,
      page: page.value,
      size: PAGE_SIZE,
    })
    items.value = result.items
    total.value = result.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '库存加载失败')
  } finally {
    loading.value = false
  }
}

async function loadLogs() {
  logsLoading.value = true
  try {
    const result = await fetchStockLogs(1, 20)
    logs.value = result.items
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '库存记录加载失败')
  } finally {
    logsLoading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

function changeStockState() {
  page.value = 1
  load()
}

function changePage(next: number) {
  page.value = next
  load()
}

function openAdjust(item: MerchantInventoryItem) {
  current.value = item
  adjustForm.stock = item.stock
  adjustForm.reason = ''
  dialogVisible.value = true
}

async function submitAdjust() {
  if (!current.value) return
  if (adjustForm.stock === current.value.stock) {
    ElMessage.warning('库存没有变化，无需调整')
    return
  }
  if (!adjustForm.reason.trim()) {
    ElMessage.warning('请填写调整原因')
    return
  }
  adjusting.value = true
  try {
    await adjustSkuStock(current.value.skuId, adjustForm.stock, adjustForm.reason.trim())
    ElMessage.success('库存已调整，变更记录已生成')
    dialogVisible.value = false
    await Promise.all([load(), loadLogs()])
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '库存调整失败')
  } finally {
    adjusting.value = false
  }
}
</script>

<template>
  <div class="inventory-page">
    <header class="page-heading">
      <div>
        <p class="eyebrow">STOCK CONTROL</p>
        <h1>库存管理</h1>
        <p class="heading-sub">手工调整必须填写原因；支付、售后退款与换货补发也会生成库存变更记录。</p>
      </div>
    </header>

    <div class="toolbar">
      <div class="search-box">
        <el-input
          v-model="keyword"
          placeholder="搜索商品或 SKU"
          clearable
          @keyup.enter="search"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button plain @click="search">搜索</el-button>
      </div>
      <el-select
        v-model="stockState"
        style="width: 150px"
        @change="changeStockState"
      >
        <el-option label="全部库存" value="" />
        <el-option label="低库存（1—5）" value="LOW" />
        <el-option label="已售罄" value="OUT" />
      </el-select>
      <el-button text :loading="loading" @click="load">
        <el-icon><Refresh /></el-icon>
        刷新
      </el-button>
    </div>

    <section class="panel" v-loading="loading">
      <el-empty
        v-if="!loading && items.length === 0"
        :description="stockState ? '暂无符合筛选条件的 SKU' : '暂无 SKU 库存数据'"
      />
      <el-table v-else :data="items" row-key="skuId">
        <el-table-column label="商品" min-width="240">
          <template #default="{ row }">
            <div class="product-cell">
              <strong>{{ row.spuTitle }}</strong>
              <span>{{ row.skuName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="价格" width="110">
          <template #default="{ row }">{{ formatPrice(row.priceCents) }}</template>
        </el-table-column>
        <el-table-column label="库存" width="110">
          <template #default="{ row }">
            <el-tag v-if="row.stock <= 0" type="danger" effect="plain">售罄</el-tag>
            <span v-else :class="{ low: row.stock <= 5 }">{{ row.stock }}</span>
          </template>
        </el-table-column>
        <el-table-column label="SKU 状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.active ? 'success' : 'info'" size="small" effect="plain">
              {{ row.active ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="商品状态" width="140">
          <template #default="{ row }">
            <el-tag
              :type="row.spuStatus === 'ON_SALE' ? 'success' : row.spuStatus === 'FORCED_OFF' ? 'danger' : 'info'"
              size="small"
              effect="plain"
            >
              {{ row.spuStatusLabel }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button text size="small" type="primary" @click="openAdjust(row as MerchantInventoryItem)">
              调整库存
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

    <section class="panel" v-loading="logsLoading">
      <div class="panel-heading">
        <div>
          <p class="eyebrow">STOCK LOGS</p>
          <h2>最近库存变更</h2>
        </div>
        <span class="count-note">最近 20 条</span>
      </div>
      <el-empty v-if="!logsLoading && logs.length === 0" description="暂无库存变更记录" />
      <el-table v-else :data="logs" row-key="id" size="small">
        <el-table-column label="商品 / SKU" min-width="220">
          <template #default="{ row }">
            <strong class="log-title">{{ row.spuTitle }}</strong>
            <span class="log-sub">{{ row.skuName }}</span>
          </template>
        </el-table-column>
        <el-table-column label="变更" width="140">
          <template #default="{ row }">
            <span class="stock-change">
              {{ row.beforeStock }} → <strong>{{ row.afterStock }}</strong>
              <em :class="row.delta >= 0 ? 'up' : 'down'">
                {{ row.delta >= 0 ? '+' : '' }}{{ row.delta }}
              </em>
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="sourceLabel" label="来源" width="120" />
        <el-table-column prop="reason" label="原因" min-width="180" show-overflow-tooltip />
        <el-table-column prop="operatorName" label="操作人" width="100" />
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
      </el-table>
    </section>

    <el-dialog v-model="dialogVisible" title="调整库存" width="440px" destroy-on-close>
      <div v-if="current" class="adjust-summary">
        <span>商品</span>
        <strong>{{ current.spuTitle }}</strong>
        <span>SKU</span>
        <strong>{{ current.skuName }}</strong>
        <span>当前库存</span>
        <strong>{{ current.stock }}</strong>
      </div>
      <el-form label-position="top">
        <el-form-item label="调整后库存">
          <el-input-number v-model="adjustForm.stock" :min="0" :max="99999" controls-position="right" />
        </el-form-item>
        <el-form-item label="调整原因">
          <el-input
            v-model="adjustForm.reason"
            type="textarea"
            :rows="3"
            maxlength="200"
            show-word-limit
            placeholder="例如：盘点补货、损耗、供应商到货"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="adjusting" @click="submitAdjust">确认调整</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.inventory-page {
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

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 14px 0;
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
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

.product-cell,
.log-title,
.log-sub {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.product-cell strong,
.log-title {
  font-size: 13px;
}

.product-cell span,
.log-sub {
  font-size: 11px;
  color: var(--muted);
}

.low {
  color: #b44935;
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

.count-note {
  font-size: 11px;
  color: var(--muted);
}

.stock-change {
  font-size: 12px;
}

.stock-change em {
  margin-left: 6px;
  font-style: normal;
  font-size: 11px;
}

.stock-change em.up {
  color: var(--brand);
}

.stock-change em.down {
  color: #b44935;
}

.pagination {
  display: flex;
  justify-content: center;
  padding-top: 16px;
}

.adjust-summary {
  display: grid;
  grid-template-columns: auto 1fr;
  gap: 7px 14px;
  margin-bottom: 18px;
  padding: 14px;
  font-size: 11px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 10px;
}

.adjust-summary span {
  color: var(--muted);
}

.adjust-summary strong {
  font-weight: 500;
}

@media (max-width: 680px) {
  .toolbar {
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
