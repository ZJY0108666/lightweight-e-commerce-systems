<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Search, Van } from '@element-plus/icons-vue'
import {
  approveAfterSale,
  completeAfterSaleRefund,
  fetchExchangeSkus,
  fetchMerchantAfterSales,
  receiveAfterSale,
  rejectAfterSale,
  reshipAfterSale,
} from '../../api/merchant'
import type { AfterSale, AfterSaleStatus, SkuInfo } from '../../types'
import {
  afterSaleStatusBadgeClass,
  afterSaleStatusOptions,
  formatDateTime,
  formatPrice,
} from '../../utils/format'

const status = ref<AfterSaleStatus | ''>('')
const keyword = ref('')
const dateRange = ref<[string, string] | null>(null)
const list = ref<AfterSale[]>([])
const total = ref(0)
const page = ref(1)
const loading = ref(false)
const actingNo = ref<string | null>(null)

const reshipVisible = ref(false)
const reshipTarget = ref<AfterSale | null>(null)
const exchangeSkus = ref<SkuInfo[]>([])
const reshipSaving = ref(false)
const reshipForm = reactive<{
  exchangeSkuId: number | null
  quantity: number
  logisticsCompany: string
  logisticsNo: string
}>({
  exchangeSkuId: null,
  quantity: 1,
  logisticsCompany: '顺丰速运',
  logisticsNo: '',
})

const PAGE_SIZE = 10

onMounted(load)

watch([status, dateRange], () => {
  page.value = 1
  load()
})

async function load() {
  loading.value = true
  try {
    const result = await fetchMerchantAfterSales({
      status: status.value,
      keyword: keyword.value.trim(),
      from: dateRange.value?.[0],
      to: dateRange.value?.[1],
      page: page.value,
      size: PAGE_SIZE,
    })
    list.value = result.items
    total.value = result.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '售后加载失败')
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

function resetFilters() {
  keyword.value = ''
  dateRange.value = null
  page.value = 1
  load()
}

function changePage(nextPage: number) {
  page.value = nextPage
  load()
}

function skuLabel(sku: SkuInfo): string {
  return `${sku.name} · ${formatPrice(sku.priceCents)} · 库存 ${sku.stock}`
}

async function approve(item: AfterSale) {
  if (actingNo.value) return
  actingNo.value = item.afterSaleNo
  try {
    await approveAfterSale(item.afterSaleNo)
    ElMessage.success('已同意售后')
    await load()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '审核失败')
  } finally {
    actingNo.value = null
  }
}

async function reject(item: AfterSale) {
  if (actingNo.value) return
  try {
    const result = await ElMessageBox.prompt('请输入拒绝理由', '拒绝售后', {
      confirmButtonText: '拒绝',
      cancelButtonText: '返回',
      inputType: 'textarea',
      inputPlaceholder: '例如：商品已出库，无法取消',
      inputValidator: (value) => {
        if (!value || !value.trim()) return '请填写拒绝理由'
        return value.trim().length <= 500 || '拒绝理由最多 500 字'
      },
    })
    const reason = (result.value ?? '').trim()
    if (!reason) return
    actingNo.value = item.afterSaleNo
    await rejectAfterSale(item.afterSaleNo, reason)
    ElMessage.success('已拒绝售后')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error instanceof Error ? error.message : '拒绝失败')
    }
  } finally {
    actingNo.value = null
  }
}

async function receive(item: AfterSale) {
  if (actingNo.value) return
  try {
    await ElMessageBox.confirm('确认已经收到买家退回的商品吗？', '确认收到退货', {
      type: 'info',
      confirmButtonText: '确认收货',
      cancelButtonText: '还没收到',
    })
    actingNo.value = item.afterSaleNo
    await receiveAfterSale(item.afterSaleNo)
    ElMessage.success('已确认收到退货')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error instanceof Error ? error.message : '确认失败')
    }
  } finally {
    actingNo.value = null
  }
}

async function openReship(item: AfterSale) {
  if (actingNo.value) return
  actingNo.value = item.afterSaleNo
  try {
    const options = await fetchExchangeSkus(item.afterSaleNo)
    if (options.length === 0) {
      ElMessage.warning('该订单没有可换出的 SKU')
      return
    }
    exchangeSkus.value = options
    reshipTarget.value = item
    reshipForm.exchangeSkuId = options[0].id
    reshipForm.quantity = 1
    reshipForm.logisticsCompany = '顺丰速运'
    reshipForm.logisticsNo = ''
    reshipVisible.value = true
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '换出 SKU 加载失败')
  } finally {
    actingNo.value = null
  }
}

async function submitReship() {
  if (!reshipTarget.value || !reshipForm.exchangeSkuId) {
    ElMessage.warning('请选择换出 SKU')
    return
  }
  if (!reshipForm.logisticsCompany.trim() || !reshipForm.logisticsNo.trim()) {
    ElMessage.warning('请填写物流公司和物流单号')
    return
  }
  reshipSaving.value = true
  try {
    await reshipAfterSale(reshipTarget.value.afterSaleNo, {
      exchangeSkuId: reshipForm.exchangeSkuId,
      quantity: reshipForm.quantity,
      logisticsCompany: reshipForm.logisticsCompany.trim(),
      logisticsNo: reshipForm.logisticsNo.trim(),
    })
    ElMessage.success('换货补发成功')
    reshipVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '补发失败')
  } finally {
    reshipSaving.value = false
  }
}

async function completeRefund(item: AfterSale) {
  if (actingNo.value) return
  try {
    await ElMessageBox.confirm('确认完成退款吗？订单将变为已退款。', '完成退款', {
      type: 'warning',
      confirmButtonText: '完成退款',
      cancelButtonText: '再等等',
    })
    actingNo.value = item.afterSaleNo
    await completeAfterSaleRefund(item.afterSaleNo)
    ElMessage.success('退款已完成')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error instanceof Error ? error.message : '退款失败')
    }
  } finally {
    actingNo.value = null
  }
}
</script>

<template>
  <div class="merchant-sales">
    <header class="page-heading">
      <div>
        <p class="eyebrow">AFTER-SALES</p>
        <h1>售后处理</h1>
        <p class="heading-sub">审核售后、确认退货、换货补发和退款。</p>
      </div>
      <el-button text :loading="loading" @click="load">
        <el-icon><Refresh /></el-icon>
        刷新
      </el-button>
    </header>

    <div class="filter-toolbar">
      <el-input
        v-model="keyword"
        placeholder="搜索售后单号、订单号或原因"
        clearable
        style="width: 260px"
        @keyup.enter="search"
        @clear="search"
      >
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
      <el-date-picker
        v-model="dateRange"
        type="daterange"
        value-format="YYYY-MM-DD"
        range-separator="至"
        start-placeholder="申请开始"
        end-placeholder="申请结束"
        style="width: 250px"
      />
      <el-button plain @click="search">查询</el-button>
      <el-button text @click="resetFilters">重置</el-button>
    </div>

    <div class="status-tabs">
      <button
        v-for="option in afterSaleStatusOptions"
        :key="option.value"
        type="button"
        class="status-chip"
        :class="{ active: status === option.value }"
        @click="status = option.value"
      >
        {{ option.label }}
      </button>
    </div>

    <div v-loading="loading" class="sale-list">
      <el-empty v-if="!loading && list.length === 0" description="暂无售后单" />

      <article v-for="item in list" :key="item.afterSaleNo" class="sale-card">
        <header class="sale-head">
          <div>
            <span class="sale-no">{{ item.afterSaleNo }}</span>
            <span class="sale-time">{{ formatDateTime(item.createdAt) }}</span>
          </div>
          <div class="sale-tags">
            <span class="sale-badge type">{{ item.typeLabel }}</span>
            <span class="sale-badge" :class="afterSaleStatusBadgeClass(item.status)">
              {{ item.statusLabel }}
            </span>
          </div>
        </header>

        <div class="sale-body">
          <div class="buyer-info">
            <strong>{{ item.receiver }}</strong>
            <span>{{ item.phone }}</span>
            <span class="address">{{ item.addressLine }}</span>
          </div>

          <div class="sale-summary">
            <span>订单 {{ item.orderNo }}</span>
            <span>原因：{{ item.reason }}</span>
            <span>退款金额 <strong>{{ formatPrice(item.refundAmountCents) }}</strong></span>
          </div>

          <div class="sale-items">
            <div v-for="orderItem in item.items" :key="`${orderItem.skuId}-${orderItem.spuTitle}`" class="sale-item">
              <img :src="orderItem.mainImage" :alt="orderItem.spuTitle" />
              <span>{{ orderItem.spuTitle }} · {{ orderItem.skuName }} × {{ orderItem.quantity }}</span>
            </div>
          </div>

          <div v-if="item.returnAddress" class="extra-info">
            退货地址：{{ item.returnAddress }}
          </div>
          <div v-if="item.returnLogisticsCompany" class="extra-info">
            <el-icon><Van /></el-icon>
            退货物流：{{ item.returnLogisticsCompany }} · {{ item.returnLogisticsNo }}
          </div>
          <div v-if="item.exchangeSkuName" class="extra-info">
            换出 SKU：{{ item.exchangeSkuName }} × {{ item.exchangeQuantity }}
          </div>
          <div v-if="item.reshipLogisticsCompany" class="extra-info">
            补发物流：{{ item.reshipLogisticsCompany }} · {{ item.reshipLogisticsNo }}
          </div>
          <div v-if="item.rejectReason" class="extra-info danger">
            拒绝理由：{{ item.rejectReason }}
          </div>
          <div v-if="item.status === 'PENDING_BUYER_RETURN'" class="deadline">
            退货截止：{{ formatDateTime(item.returnDeadline) }}
          </div>
          <div v-if="item.status === 'PENDING_MERCHANT_RECEIPT'" class="deadline">
            收货确认截止：{{ formatDateTime(item.receiptDeadline) }}
          </div>
        </div>

        <footer class="sale-foot">
          <span class="foot-note">
            {{ item.typeLabel }} · {{ item.statusLabel }}
          </span>
          <div class="sale-actions">
            <template v-if="item.status === 'PENDING_MERCHANT_REVIEW'">
              <el-button text type="danger" @click="reject(item)">拒绝</el-button>
              <el-button type="primary" @click="approve(item)">同意</el-button>
            </template>
            <el-button
              v-else-if="item.status === 'PENDING_MERCHANT_RECEIPT'"
              type="primary"
              @click="receive(item)"
            >
              确认收到退货
            </el-button>
            <el-button
              v-else-if="item.status === 'PENDING_RESHIP'"
              type="primary"
              @click="openReship(item)"
            >
              换货补发
            </el-button>
            <el-button
              v-else-if="item.status === 'REFUNDING'"
              type="primary"
              @click="completeRefund(item)"
            >
              确认退款完成
            </el-button>
            <span v-else class="action-note">
              {{
                item.status === 'COMPLETED'
                  ? '售后已完成'
                  : item.status === 'REJECTED'
                    ? '已拒绝'
                    : item.status === 'CLOSED'
                      ? '已关闭'
                      : item.status === 'PENDING_BUYER_RETURN'
                        ? '等待买家填写退货物流'
                        : '等待后续操作'
              }}
            </span>
          </div>
        </footer>
      </article>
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

    <el-dialog v-model="reshipVisible" title="换货补发" width="520px" destroy-on-close>
      <div v-if="reshipTarget" class="reship-summary">
        <span>售后单</span>
        <strong>{{ reshipTarget.afterSaleNo }}</strong>
        <span>订单</span>
        <strong>{{ reshipTarget.orderNo }}</strong>
      </div>
      <el-form label-position="top" class="reship-form">
        <el-form-item label="换出 SKU">
          <el-select v-model="reshipForm.exchangeSkuId" placeholder="请选择换出 SKU" style="width: 100%">
            <el-option
              v-for="sku in exchangeSkus"
              :key="sku.id"
              :label="skuLabel(sku)"
              :value="sku.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="补发数量">
          <el-input-number v-model="reshipForm.quantity" :min="1" :max="99" />
        </el-form-item>
        <el-form-item label="物流公司">
          <el-input v-model="reshipForm.logisticsCompany" maxlength="50" />
        </el-form-item>
        <el-form-item label="物流单号">
          <el-input v-model="reshipForm.logisticsNo" maxlength="50" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="reshipVisible = false">取消</el-button>
        <el-button type="primary" :loading="reshipSaving" @click="submitReship">确认补发</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.merchant-sales {
  display: flex;
  flex-direction: column;
  gap: 20px;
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

.filter-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.status-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding: 14px 0;
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}

.status-chip {
  padding: 8px 13px;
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

.sale-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-height: 200px;
}

.sale-card {
  overflow: hidden;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--line);
  border-radius: 16px;
}

.sale-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 13px 18px;
  background: rgba(246, 243, 234, 0.6);
  border-bottom: 1px solid var(--line);
}

.sale-head > div:first-child {
  display: flex;
  align-items: baseline;
  gap: 14px;
}

.sale-no {
  font-family: var(--mono);
  font-size: 12px;
}

.sale-time {
  font-size: 11px;
  color: #9a9587;
}

.sale-tags {
  display: flex;
  gap: 6px;
}

.sale-body {
  padding: 14px 18px;
}

.buyer-info {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 14px;
  padding-bottom: 10px;
  font-size: 11px;
  color: var(--muted);
  border-bottom: 1px solid rgba(227, 222, 209, 0.55);
}

.buyer-info strong {
  color: var(--ink);
}

.buyer-info .address {
  flex-basis: 100%;
}

.sale-summary {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 18px;
  padding: 10px 0;
  font-size: 11px;
  color: var(--muted);
}

.sale-summary strong {
  color: var(--accent);
}

.sale-items {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

.sale-item {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 11px;
  color: var(--muted);
}

.sale-item img {
  width: 48px;
  height: 38px;
  object-fit: cover;
  border-radius: 7px;
  background: #e8e1d3;
}

.extra-info {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 8px;
  padding: 8px 10px;
  font-size: 11px;
  color: var(--brand);
  background: #eef6f2;
  border-radius: 8px;
}

.extra-info.danger {
  color: #b44935;
  background: #fbeeeb;
}

.deadline {
  margin-top: 8px;
  font-size: 11px;
  color: #b44935;
}

.sale-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 13px 18px;
  background: rgba(251, 250, 246, 0.6);
  border-top: 1px solid var(--line);
}

.foot-note {
  font-size: 11px;
  color: #9a9587;
}

.sale-actions {
  display: flex;
  align-items: center;
  gap: 6px;
}

.action-note {
  font-size: 11px;
  color: #9a9587;
}

.pagination {
  display: flex;
  justify-content: center;
  padding-top: 8px;
}

.reship-summary {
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

.reship-summary span {
  color: var(--muted);
}

.reship-form :deep(.el-form-item) {
  margin-bottom: 16px;
}

@media (max-width: 640px) {
  .page-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .sale-head {
    align-items: flex-start;
    flex-direction: column;
  }

  .sale-head > div:first-child {
    flex-direction: column;
    gap: 4px;
  }

  .sale-foot {
    align-items: flex-start;
    flex-direction: column;
  }

  .sale-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
