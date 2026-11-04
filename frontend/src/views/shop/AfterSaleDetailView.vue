<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Location, Van } from '@element-plus/icons-vue'
import { cancelAfterSale, fetchAfterSale, submitReturnLogistics } from '../../api/afterSale'
import type { AfterSale } from '../../types'
import { afterSaleStatusBadgeClass, formatDateTime, formatPrice } from '../../utils/format'

interface TimelineEvent {
  time: string | null | undefined
  label: string
  desc?: string
  type?: 'primary' | 'success' | 'warning' | 'danger' | 'info'
}

const route = useRoute()
const router = useRouter()

const afterSale = ref<AfterSale | null>(null)
const loading = ref(true)
const error = ref('')
const submittingReturn = ref(false)
const returnForm = reactive({
  logisticsCompany: '中通',
  logisticsNo: '',
})

onMounted(load)

async function load() {
  loading.value = true
  error.value = ''
  try {
    afterSale.value = await fetchAfterSale(route.params.afterSaleNo as string)
  } catch (e) {
    error.value = e instanceof Error ? e.message : '售后加载失败'
  } finally {
    loading.value = false
  }
}

const canCancel = computed(() => afterSale.value?.status === 'PENDING_MERCHANT_REVIEW')
const needReturnLogistics = computed(() => afterSale.value?.status === 'PENDING_BUYER_RETURN')

const guidance = computed(() => {
  switch (afterSale.value?.status) {
    case 'PENDING_MERCHANT_REVIEW':
      return '等待商家审核；48 小时内未处理将自动同意。'
    case 'PENDING_BUYER_RETURN':
      return '请按退货地址寄回商品，并在下方填写退货物流；超时未填写将自动关闭。'
    case 'PENDING_MERCHANT_RECEIPT':
      return '已提交退货物流，等待商家确认收到退货。'
    case 'PENDING_RESHIP':
      return '商家已确认收到退货，等待换货补发。'
    case 'REFUNDING':
      return '商家正在处理退款，完成后订单会变为已退款。'
    case 'COMPLETED':
      return '售后已完成。'
    case 'REJECTED':
      return '商家已拒绝售后，订单回到申请前状态。'
    case 'CLOSED':
      return '售后已关闭，订单回到申请前状态。'
    default:
      return ''
  }
})

const timeline = computed<TimelineEvent[]>(() => {
  const sale = afterSale.value
  if (!sale) return []
  const events: TimelineEvent[] = [
    { time: sale.createdAt, label: '提交售后申请', desc: sale.reason, type: 'primary' },
  ]
  if (sale.reviewedAt) {
    if (sale.status === 'REJECTED') {
      events.push({
        time: sale.reviewedAt,
        label: '商家拒绝售后',
        desc: sale.rejectReason || undefined,
        type: 'danger',
      })
    } else {
      events.push({ time: sale.reviewedAt, label: '商家审核通过', type: 'success' })
    }
  }
  if (sale.returnShippedAt) {
    events.push({
      time: sale.returnShippedAt,
      label: '买家寄回商品',
      desc: [sale.returnLogisticsCompany, sale.returnLogisticsNo].filter(Boolean).join(' · '),
      type: 'primary',
    })
  }
  if (sale.receivedAt) {
    events.push({ time: sale.receivedAt, label: '商家确认收到退货', type: 'success' })
  }
  if (sale.type === 'EXCHANGE' && sale.completedAt) {
    events.push({
      time: sale.completedAt,
      label: '商家换货补发',
      desc: [sale.exchangeSkuName, sale.reshipLogisticsCompany, sale.reshipLogisticsNo]
        .filter(Boolean)
        .join(' · '),
      type: 'success',
    })
  } else if (sale.completedAt) {
    events.push({ time: sale.completedAt, label: '退款完成', type: 'success' })
  }
  if (sale.closedAt) {
    events.push({ time: sale.closedAt, label: '售后关闭', type: 'info' })
  }
  return events
})

async function submitReturn() {
  if (!afterSale.value) return
  if (!returnForm.logisticsCompany.trim() || !returnForm.logisticsNo.trim()) {
    ElMessage.warning('请填写物流公司和物流单号')
    return
  }
  submittingReturn.value = true
  try {
    afterSale.value = await submitReturnLogistics(afterSale.value.afterSaleNo, {
      logisticsCompany: returnForm.logisticsCompany.trim(),
      logisticsNo: returnForm.logisticsNo.trim(),
    })
    ElMessage.success('退货物流已提交')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '退货物流提交失败')
  } finally {
    submittingReturn.value = false
  }
}

async function cancel() {
  if (!afterSale.value) return
  try {
    await ElMessageBox.confirm('撤销后订单回到申请前状态，确定撤销吗？', '撤销售后', {
      type: 'warning',
      confirmButtonText: '撤销',
      cancelButtonText: '保留',
    })
    afterSale.value = await cancelAfterSale(afterSale.value.afterSaleNo)
    ElMessage.success('已撤销售后')
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error instanceof Error ? error.message : '撤销失败')
    }
  }
}

function goOrder() {
  if (afterSale.value) {
    router.push({ name: 'shop-order-detail', params: { orderNo: afterSale.value.orderNo } })
  }
}
</script>

<template>
  <div class="after-sale-detail" v-loading="loading">
    <button type="button" class="back-link" @click="router.push({ name: 'shop-after-sales' })">
      <el-icon><ArrowLeft /></el-icon>
      返回售后列表
    </button>

    <el-empty v-if="!loading && error" :description="error">
      <el-button type="primary" plain @click="router.push({ name: 'shop-after-sales' })">
        回到我的售后
      </el-button>
    </el-empty>

    <template v-else-if="afterSale">
      <header class="sale-heading">
        <div>
          <p class="eyebrow">AFTER-SALE DETAIL</p>
          <h1>售后详情</h1>
          <p class="sale-no">{{ afterSale.afterSaleNo }}</p>
          <p class="sale-no">店铺 {{ afterSale.shopName || `#${afterSale.shopId}` }}</p>
        </div>
        <div class="heading-actions">
          <span class="sale-badge type">{{ afterSale.typeLabel }}</span>
          <span class="sale-badge" :class="afterSaleStatusBadgeClass(afterSale.status)">
            {{ afterSale.statusLabel }}
          </span>
        </div>
      </header>

      <el-alert
        :title="guidance"
        :type="afterSale.status === 'REJECTED' || afterSale.status === 'CLOSED' ? 'info' : 'warning'"
        :closable="false"
        show-icon
      />

      <section class="panel">
        <p class="eyebrow">TIMELINE</p>
        <h2>处理进度</h2>
        <el-timeline class="timeline">
          <el-timeline-item
            v-for="event in timeline"
            :key="`${event.label}-${event.time}`"
            :timestamp="formatDateTime(event.time)"
            :type="event.type"
            placement="top"
          >
            <strong>{{ event.label }}</strong>
            <p v-if="event.desc">{{ event.desc }}</p>
          </el-timeline-item>
        </el-timeline>
      </section>

      <div class="info-grid">
        <section class="panel">
          <p class="eyebrow">SUMMARY</p>
          <h2>售后信息</h2>
          <dl class="info-list">
            <div><dt>关联订单</dt><dd>{{ afterSale.orderNo }}</dd></div>
            <div><dt>售后类型</dt><dd>{{ afterSale.typeLabel }}</dd></div>
            <div><dt>退款金额</dt><dd>{{ formatPrice(afterSale.refundAmountCents) }}</dd></div>
            <div><dt>申请原因</dt><dd>{{ afterSale.reason }}</dd></div>
            <div><dt>创建时间</dt><dd>{{ formatDateTime(afterSale.createdAt) }}</dd></div>
            <div v-if="afterSale.reviewDeadline">
              <dt>审核截止</dt><dd>{{ formatDateTime(afterSale.reviewDeadline) }}</dd>
            </div>
          </dl>
        </section>

        <section class="panel">
          <p class="eyebrow">LOGISTICS</p>
          <h2><el-icon><Van /></el-icon> 退货 / 补发</h2>
          <dl class="info-list">
            <div v-if="afterSale.returnAddress">
              <dt><el-icon><Location /></el-icon> 退货地址</dt>
              <dd>{{ afterSale.returnAddress }}</dd>
            </div>
            <div v-if="afterSale.returnLogisticsCompany">
              <dt>退货物流</dt>
              <dd>{{ afterSale.returnLogisticsCompany }} · {{ afterSale.returnLogisticsNo }}</dd>
            </div>
            <div v-if="afterSale.exchangeSkuName">
              <dt>换出 SKU</dt>
              <dd>{{ afterSale.exchangeSkuName }} × {{ afterSale.exchangeQuantity }}</dd>
            </div>
            <div v-if="afterSale.reshipLogisticsCompany">
              <dt>补发物流</dt>
              <dd>{{ afterSale.reshipLogisticsCompany }} · {{ afterSale.reshipLogisticsNo }}</dd>
            </div>
            <div v-if="afterSale.rejectReason">
              <dt>拒绝理由</dt>
              <dd>{{ afterSale.rejectReason }}</dd>
            </div>
            <div v-if="!afterSale.returnAddress && !afterSale.returnLogisticsCompany && !afterSale.reshipLogisticsCompany">
              <dt>物流信息</dt>
              <dd>暂无</dd>
            </div>
          </dl>
        </section>
      </div>

      <section class="panel">
        <p class="eyebrow">ITEMS</p>
        <h2>关联商品</h2>
        <div class="item-list">
          <div v-for="item in afterSale.items" :key="`${item.skuId}-${item.spuTitle}`" class="item-row">
            <img :src="item.mainImage" :alt="item.spuTitle" />
            <div class="item-main">
              <strong>{{ item.spuTitle }}</strong>
              <span>{{ item.skuName }} · {{ formatPrice(item.priceCents) }} × {{ item.quantity }}</span>
            </div>
            <span class="item-subtotal">{{ formatPrice(item.subtotalCents) }}</span>
          </div>
        </div>
      </section>

      <section v-if="needReturnLogistics" class="panel return-panel">
        <p class="eyebrow">RETURN</p>
        <h2>填写退货物流</h2>
        <p v-if="afterSale.returnAddress" class="return-address">
          请寄回：{{ afterSale.returnAddress }}
        </p>
        <div class="return-form">
          <el-input v-model="returnForm.logisticsCompany" placeholder="物流公司" maxlength="50" />
          <el-input v-model="returnForm.logisticsNo" placeholder="物流单号" maxlength="50" />
          <el-button type="primary" :loading="submittingReturn" @click="submitReturn">
            提交退货物流
          </el-button>
        </div>
        <p class="deadline">退货截止：{{ formatDateTime(afterSale.returnDeadline) }}</p>
      </section>

      <div class="action-row">
        <el-button plain @click="goOrder">查看订单</el-button>
        <el-button v-if="canCancel" text type="danger" @click="cancel">撤销申请</el-button>
      </div>
    </template>
  </div>
</template>

<style scoped>
.after-sale-detail {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.back-link {
  align-self: flex-start;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 0;
  font: inherit;
  font-size: 12px;
  color: var(--muted);
  background: transparent;
  border: 0;
  cursor: pointer;
}

.back-link:hover {
  color: var(--brand);
}

.sale-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
}

.eyebrow {
  margin: 0 0 9px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.sale-heading h1 {
  margin: 0;
  font-size: clamp(30px, 4vw, 44px);
  letter-spacing: -0.03em;
}

.sale-no {
  margin: 10px 0 0;
  font-family: var(--mono);
  font-size: 12px;
  color: var(--muted);
}

.heading-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.panel {
  padding: 24px;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.panel h2 {
  display: flex;
  align-items: center;
  gap: 7px;
  margin: 0 0 16px;
  font-size: 19px;
}

.timeline {
  padding-left: 4px;
}

.timeline strong {
  font-size: 13px;
}

.timeline p {
  margin: 5px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--muted);
}

.info-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}

.info-list {
  display: grid;
  gap: 0;
  margin: 0;
}

.info-list div {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
  padding: 9px 0;
  border-bottom: 1px solid rgba(227, 222, 209, 0.65);
}

.info-list div:last-child {
  border-bottom: 0;
}

.info-list dt {
  flex: 0 0 auto;
  font-size: 11px;
  color: var(--muted);
}

.info-list dd {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  text-align: right;
  color: var(--ink);
}

.item-list {
  display: flex;
  flex-direction: column;
}

.item-row {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 11px 0;
  border-bottom: 1px solid rgba(227, 222, 209, 0.6);
}

.item-row:last-child {
  border-bottom: 0;
}

.item-row img {
  width: 66px;
  height: 54px;
  object-fit: cover;
  border-radius: 9px;
  background: #e8e1d3;
}

.item-main {
  display: flex;
  flex-direction: column;
  gap: 4px;
  flex: 1;
}

.item-main strong {
  font-size: 13px;
}

.item-main span {
  font-size: 11px;
  color: var(--muted);
}

.item-subtotal {
  font-family: var(--mono);
  font-size: 12px;
  color: var(--ink);
}

.return-address {
  margin: -4px 0 16px;
  font-size: 12px;
  line-height: 1.7;
  color: var(--muted);
}

.return-form {
  display: grid;
  grid-template-columns: 1fr 1fr auto;
  gap: 10px;
}

.deadline {
  margin: 12px 0 0;
  font-size: 11px;
  color: #b44935;
}

.action-row {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

@media (max-width: 760px) {
  .sale-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .info-grid {
    grid-template-columns: 1fr;
  }

  .return-form {
    grid-template-columns: 1fr;
  }

  .after-sale-detail {
    padding-bottom: env(safe-area-inset-bottom);
  }
}
</style>
