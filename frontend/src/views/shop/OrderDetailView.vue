<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Location, Stamp, Van } from '@element-plus/icons-vue'
import AfterSaleApplyDialog from '../../components/AfterSaleApplyDialog.vue'
import ReviewDialog from '../../components/ReviewDialog.vue'
import ReviewImages from '../../components/ReviewImages.vue'
import { fetchAfterSaleByOrder } from '../../api/afterSale'
import { cancelOrder, confirmOrder, fetchOrder } from '../../api/order'
import { fetchOrderReviews } from '../../api/review'
import { useCartStore } from '../../stores/cart'
import type { AfterSale, Order, OrderItem, Review } from '../../types'
import { formatDateTime, formatPrice, orderStatusTagType } from '../../utils/format'
import { reorderOrderItems } from '../../utils/reorder'

const route = useRoute()
const router = useRouter()
const cart = useCartStore()
const reordering = ref(false)

const order = ref<Order | null>(null)
const afterSale = ref<AfterSale | null>(null)
const orderReviews = ref<Review[]>([])
const applyDialogVisible = ref(false)
const reviewDialogVisible = ref(false)
const reviewingItem = ref<OrderItem | null>(null)
const loading = ref(true)
const error = ref('')

onMounted(load)

async function load() {
  loading.value = true
  error.value = ''
  try {
    order.value = await fetchOrder(route.params.orderNo as string)
    await Promise.all([loadAfterSale(), loadReviews()])
    if (route.query.review === '1' && order.value) {
      const target = order.value.items.find((item) => canReview(item))
      if (target) {
        openReview(target)
      } else {
        ElMessage.info('暂无可评价的商品')
      }
      const query = { ...route.query }
      delete query.review
      await router.replace({ query })
    }
  } catch (e) {
    error.value = e instanceof Error ? e.message : '订单加载失败'
  } finally {
    loading.value = false
  }
}

async function loadReviews() {
  try {
    orderReviews.value = await fetchOrderReviews(route.params.orderNo as string)
  } catch {
    orderReviews.value = []
  }
}

function reviewFor(orderItemId: number): Review | undefined {
  return orderReviews.value.find((review) => review.orderItemId === orderItemId)
}

function canReview(item: OrderItem): boolean {
  if (!order.value || order.value.status !== 'COMPLETED') return false
  if (item.reviewed || reviewFor(item.id)) return false
  if (!order.value.reviewDeadline) return false
  return new Date(order.value.reviewDeadline).getTime() > Date.now()
}

function openReview(item: OrderItem) {
  reviewingItem.value = item
  reviewDialogVisible.value = true
}

const reviewHint = computed(() => {
  if (!order.value) return ''
  switch (order.value.status) {
    case 'PENDING_PAYMENT':
      return '支付并确认收货后可评价商品'
    case 'PENDING_SHIPMENT':
    case 'PENDING_RECEIPT':
      return order.value.fulfillmentType === 'PICKUP' && order.value.status === 'PENDING_SHIPMENT'
        ? '取餐完成后可评价商品'
        : '确认收货后可评价商品'
    case 'AFTER_SALE':
      return '售后处理中，暂不能评价商品'
    case 'REFUNDED':
      return '订单已退款，不能评价商品'
    default:
      return ''
  }
})

async function onReviewSubmitted() {
  await load()
}

async function loadAfterSale() {
  if (!order.value) return
  if (!['PENDING_SHIPMENT', 'COMPLETED', 'AFTER_SALE', 'REFUNDED'].includes(order.value.status)) {
    afterSale.value = null
    return
  }
  try {
    afterSale.value = await fetchAfterSaleByOrder(order.value.orderNo)
  } catch {
    afterSale.value = null
  }
}

const canApply = computed(() => {
  if (!order.value || afterSale.value) return false
  if (order.value.status === 'PENDING_SHIPMENT') return true
  if (order.value.status === 'COMPLETED' && order.value.completedAt) {
    const deadline = new Date(order.value.completedAt).getTime() + 7 * 24 * 60 * 60 * 1000
    return deadline > Date.now()
  }
  return false
})

function viewAfterSale() {
  if (!afterSale.value) return
  router.push({
    name: 'shop-after-sale-detail',
    params: { afterSaleNo: afterSale.value.afterSaleNo },
  })
}

const activeStep = computed(() => {
  if (!order.value) return 0
  switch (order.value.status) {
    case 'PENDING_PAYMENT':
      return 1
    case 'PENDING_SHIPMENT':
      return 2
    case 'PENDING_RECEIPT':
      return 3
    case 'COMPLETED':
      return 4
    case 'CANCELLED':
      return 1
    default:
      return 2
  }
})

const isCancelled = computed(() => order.value?.status === 'CANCELLED')

function goPay() {
  if (order.value) {
    router.push({ name: 'shop-pay', params: { orderNo: order.value.orderNo } })
  }
}

async function cancel() {
  if (!order.value) return
  try {
    await ElMessageBox.confirm('取消后订单不可恢复，确定取消吗？', '取消订单', {
      type: 'warning',
      confirmButtonText: '取消订单',
      cancelButtonText: '再想想',
    })
    order.value = await cancelOrder(order.value.orderNo)
    ElMessage.success('订单已取消')
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') {
      ElMessage.error(e instanceof Error ? e.message : '取消失败')
    }
  }
}

async function confirm() {
  if (!order.value) return
  try {
    await ElMessageBox.confirm('确认已经收到商品吗？', '确认收货', {
      type: 'info',
      confirmButtonText: '确认收货',
      cancelButtonText: '还没收到',
    })
    order.value = await confirmOrder(order.value.orderNo)
    ElMessage.success('已确认收货')
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') {
      ElMessage.error(e instanceof Error ? e.message : '确认失败')
    }
  }
}

const canReorder = computed(() =>
  !!order.value && ['COMPLETED', 'CANCELLED', 'PENDING_RECEIPT', 'REFUNDED'].includes(order.value.status),
)

async function reorder() {
  if (!order.value) return
  reordering.value = true
  try {
    await reorderOrderItems(order.value, cart)
  } finally {
    reordering.value = false
  }
}
</script>

<template>
  <div class="detail-page" v-loading="loading">
    <button type="button" class="back-link" @click="router.push({ name: 'shop-orders' })">
      <el-icon><ArrowLeft /></el-icon>
      返回订单列表
    </button>

    <el-empty v-if="!loading && error" :description="error">
      <el-button type="primary" plain @click="router.push({ name: 'shop-orders' })">回到我的订单</el-button>
    </el-empty>

    <template v-else-if="order">
      <header class="order-heading">
        <div>
          <p class="eyebrow">ORDER DETAIL</p>
          <h1>订单详情</h1>
          <p class="order-no">订单号 {{ order.orderNo }}</p>
          <p class="order-no">店铺：{{ order.shopName || `#${order.shopId}` }}</p>
        </div>
        <div class="heading-actions">
          <el-tag :type="orderStatusTagType(order.status)" effect="plain" size="large">
            {{ order.statusLabel }}
          </el-tag>
          <el-button
            v-if="order.status === 'PENDING_PAYMENT'"
            type="primary"
            @click="goPay"
          >
            去支付
          </el-button>
          <el-button
            v-else-if="order.status === 'PENDING_RECEIPT'"
            type="primary"
            @click="confirm"
          >
            确认收货
          </el-button>
          <el-button v-if="canReorder" plain :loading="reordering" @click="reorder">再来一单</el-button>
          <el-button v-if="afterSale" plain @click="viewAfterSale">查看售后</el-button>
          <el-button v-else-if="canApply" type="primary" plain @click="applyDialogVisible = true">
            申请售后
          </el-button>
        </div>
      </header>

      <el-alert
        v-if="afterSale"
        class="after-sale-alert"
        type="warning"
        :closable="false"
        show-icon
        :title="`售后 ${afterSale.afterSaleNo} · ${afterSale.statusLabel}`"
        :description="`${afterSale.typeLabel} · ${afterSale.reason}`"
      />

      <el-alert
        v-if="isCancelled"
        type="info"
        :closable="false"
        show-icon
        title="该订单已取消，不能继续支付或确认收货。"
      />

      <section class="panel timeline-panel">
        <el-steps
          :active="activeStep"
          :process-status="isCancelled ? 'error' : 'process'"
          finish-status="success"
          align-center
        >
          <el-step title="提交订单" :description="formatDateTime(order.createdAt)" />
          <el-step title="支付成功" :description="order.paidAt ? formatDateTime(order.paidAt) : '待支付'" />
          <el-step
            :title="order.fulfillmentType === 'PICKUP' ? '商家备餐/出餐' : '商家备餐/发货'"
            :description="
              order.fulfillmentType === 'PICKUP'
                ? (order.paidAt ? `${order.pickupDate ?? ''} ${order.pickupSlot ?? ''}`.trim() || formatDateTime(order.paidAt) : '待出餐')
                : (order.shippedAt ? formatDateTime(order.shippedAt) : '待发货')
            "
          />
          <el-step
            :title="order.fulfillmentType === 'PICKUP' ? '取餐完成' : '确认收货'"
            :description="
              order.pickedUpAt
                ? formatDateTime(order.pickedUpAt)
                : order.completedAt
                  ? formatDateTime(order.completedAt)
                  : '待完成'
            "
          />
        </el-steps>
        <p v-if="order.status === 'PENDING_PAYMENT'" class="deadline tabular-nums">
          支付截止：{{ formatDateTime(order.cancelDeadline) }}
        </p>
      </section>

      <section v-if="order.fulfillmentType === 'PICKUP'" class="panel pickup-panel">
        <p class="eyebrow">PICKUP</p>
        <h2><el-icon><Stamp /></el-icon> 到店自提</h2>
        <div class="pickup-code-box">
          <span>取餐码</span>
          <strong>{{ order.pickupCode }}</strong>
        </div>
        <dl class="info-list">
          <div><dt>自提时段</dt><dd>{{ order.pickupSlot }}</dd></div>
          <div><dt>自提日期</dt><dd>{{ order.pickupDate }}</dd></div>
          <div><dt>店铺</dt><dd>{{ order.shopName || `#${order.shopId}` }}</dd></div>
          <div><dt>联系人</dt><dd>{{ order.receiver }} · {{ order.phone }}</dd></div>
          <div><dt>状态</dt><dd>{{ order.statusLabel }}</dd></div>
        </dl>
        <p class="pickup-tip">到店把取餐码报给店员核销；核销后订单自动完成，无需确认收货。</p>
      </section>

      <div v-else class="info-grid">
        <section class="panel">
          <p class="eyebrow">DELIVERY</p>
          <h2><el-icon><Location /></el-icon> 收货信息</h2>
          <dl class="info-list">
            <div><dt>收货人</dt><dd>{{ order.receiver }}</dd></div>
            <div><dt>手机号</dt><dd>{{ order.phone }}</dd></div>
            <div><dt>地址</dt><dd>{{ order.addressLine }}</dd></div>
          </dl>
        </section>

        <section class="panel">
          <p class="eyebrow">LOGISTICS</p>
          <h2><el-icon><Van /></el-icon> 物流信息</h2>
          <dl class="info-list">
            <div><dt>物流公司</dt><dd>{{ order.logisticsCompany || '待商家发货' }}</dd></div>
            <div><dt>物流单号</dt><dd>{{ order.logisticsNo || '—' }}</dd></div>
            <div><dt>自动确认</dt><dd>{{ formatDateTime(order.autoConfirmDeadline) }}</dd></div>
          </dl>
        </section>
      </div>

      <section class="panel">
        <p class="eyebrow">ITEMS</p>
        <h2>商品清单</h2>
        <div class="item-list">
          <div v-for="item in order.items" :key="item.id" class="item-block">
            <div class="item-row">
              <img :src="item.mainImage" :alt="item.spuTitle" />
              <div class="item-main">
                <strong>{{ item.spuTitle }}</strong>
                <span>{{ item.skuName }} · {{ formatPrice(item.priceCents) }} × {{ item.quantity }}</span>
              </div>
              <span class="item-subtotal">{{ formatPrice(item.subtotalCents) }}</span>
            </div>

            <div v-if="order.status === 'COMPLETED'" class="item-review-line">
              <el-button
                v-if="canReview(item)"
                text
                type="primary"
                size="small"
                @click="openReview(item)"
              >
                评价商品
              </el-button>
              <el-tag v-else-if="item.reviewed || reviewFor(item.id)" size="small" effect="plain">
                已评价
              </el-tag>
              <span v-else-if="!order.reviewDeadline" class="review-note">暂不能评价</span>
              <span v-else class="review-note">已超过 30 天评价期限</span>
            </div>

            <div v-if="reviewFor(item.id)" class="own-review">
              <div class="own-review-head">
                <el-rate :model-value="reviewFor(item.id)?.rating" disabled size="small" />
                <span>{{ formatDateTime(reviewFor(item.id)?.createdAt) }}</span>
                <el-tag v-if="reviewFor(item.id)?.hidden" size="small" type="info" effect="plain">
                  已被平台隐藏
                </el-tag>
              </div>
              <p>{{ reviewFor(item.id)?.content }}</p>
              <ReviewImages
                v-if="reviewFor(item.id)?.images?.length"
                :images="reviewFor(item.id)?.images ?? []"
              />
              <div v-if="reviewFor(item.id)?.reply" class="own-reply">
                <strong>商家回复</strong>
                {{ reviewFor(item.id)?.reply?.content }}
              </div>
            </div>
          </div>
        </div>
        <p v-if="reviewHint" class="review-hint">{{ reviewHint }}</p>
        <div class="total-row">
          <span>订单合计</span>
          <strong>{{ formatPrice(order.totalCents) }}</strong>
        </div>
      </section>

      <section class="panel meta-panel">
        <dl class="info-list">
          <div><dt>订单号</dt><dd>{{ order.orderNo }}</dd></div>
          <div><dt>创建时间</dt><dd>{{ formatDateTime(order.createdAt) }}</dd></div>
          <div><dt>支付时间</dt><dd>{{ formatDateTime(order.paidAt) }}</dd></div>
          <div>
            <dt>{{ order.fulfillmentType === 'PICKUP' ? '核销时间' : '发货时间' }}</dt>
            <dd>
              {{ formatDateTime(order.fulfillmentType === 'PICKUP' ? order.pickedUpAt : order.shippedAt) }}
            </dd>
          </div>
          <div><dt>完成时间</dt><dd>{{ formatDateTime(order.completedAt) }}</dd></div>
        </dl>
        <div class="meta-actions">
          <el-button
            v-if="order.status === 'PENDING_PAYMENT'"
            text
            type="danger"
            @click="cancel"
          >
            取消订单
          </el-button>
        </div>
      </section>
    </template>

    <AfterSaleApplyDialog
      v-if="order"
      v-model="applyDialogVisible"
      :order="order"
    />

    <ReviewDialog
      v-if="order"
      v-model="reviewDialogVisible"
      :order-no="order.orderNo"
      :item="reviewingItem"
      @submitted="onReviewSubmitted"
    />
  </div>
</template>

<style scoped>
.detail-page {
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

.order-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
}

.after-sale-alert {
  margin-bottom: 2px;
}

.eyebrow {
  margin: 0 0 9px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.order-heading h1 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: clamp(30px, 4vw, 42px);
  letter-spacing: -0.02em;
}

.order-no {
  margin: 10px 0 0;
  font-family: var(--mono);
  font-size: 12px;
  color: var(--muted);
}

.heading-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.panel {
  padding: 24px;
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-xs);
}

.panel h2 {
  display: flex;
  align-items: center;
  gap: 7px;
  margin: 0 0 16px;
  font-size: 19px;
}

.deadline {
  margin: 18px 0 0;
  font-size: 11px;
  text-align: center;
  color: #b44935;
}

.pickup-code-box {
  display: flex;
  align-items: baseline;
  gap: 14px;
  margin: 12px 0 16px;
  padding: 14px 16px;
  background: #eef6f2;
  border: 1px solid #cfe2dc;
  border-radius: 12px;
}

.pickup-code-box span {
  font-size: 11px;
  color: var(--muted);
}

.pickup-code-box strong {
  font-family: var(--mono);
  font-size: 30px;
  font-weight: 700;
  letter-spacing: 0.18em;
  color: var(--brand);
  font-variant-numeric: tabular-nums;
}

.pickup-tip {
  margin: 10px 0 0;
  font-size: 11px;
  line-height: 1.7;
  color: #8a968f;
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

.item-block {
  padding: 11px 0;
  border-bottom: 1px solid rgba(227, 222, 209, 0.6);
}

.item-block:last-child {
  border-bottom: 0;
}

.item-row {
  display: flex;
  align-items: center;
  gap: 14px;
}

.item-review-line {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  min-height: 22px;
  padding-top: 4px;
}

.review-note {
  font-size: 10px;
  color: #9a9587;
}

.review-hint {
  margin: 6px 0 0;
  font-size: 12px;
  color: var(--muted);
}

.own-review {
  margin-top: 8px;
  padding: 10px 12px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 10px;
}

.own-review-head {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 10px;
  color: #9a9587;
}

.own-review-head span {
  margin-left: auto;
}

.own-review p {
  margin: 7px 0 0;
  font-size: 12px;
  line-height: 1.7;
  color: var(--ink);
}

.own-reply {
  margin-top: 8px;
  padding-top: 8px;
  font-size: 11px;
  line-height: 1.7;
  color: var(--muted);
  border-top: 1px dashed var(--line);
}

.own-reply strong {
  margin-right: 6px;
  color: var(--brand);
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

.total-row {
  display: flex;
  align-items: baseline;
  justify-content: flex-end;
  gap: 12px;
  padding-top: 16px;
  font-size: 12px;
  color: var(--muted);
}

.total-row strong {
  font-size: 24px;
  font-variant-numeric: tabular-nums;
  color: var(--accent);
}

.meta-panel {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
}

.meta-panel .info-list {
  flex: 1;
}

.meta-actions {
  flex: 0 0 auto;
}

@media (max-width: 760px) {
  .order-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .info-grid {
    grid-template-columns: 1fr;
  }

  .meta-panel {
    align-items: stretch;
    flex-direction: column;
  }

  .detail-page {
    padding-bottom: env(safe-area-inset-bottom);
  }

  .order-actions {
    flex-wrap: wrap;
  }
}
</style>
