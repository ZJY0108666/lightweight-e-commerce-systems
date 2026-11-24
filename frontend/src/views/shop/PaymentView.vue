<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { CircleCheck, Wallet } from '@element-plus/icons-vue'
import { fetchOrder, payOrder } from '../../api/order'
import { useCartStore } from '../../stores/cart'
import type { Order } from '../../types'
import { formatDateTime, formatPrice } from '../../utils/format'

const route = useRoute()
const router = useRouter()
const cartStore = useCartStore()

const order = ref<Order | null>(null)
const loading = ref(true)
const paying = ref(false)
const lastResult = ref<'SUCCESS' | 'FAILURE' | null>(null)
const error = ref('')
const now = ref(Date.now())
let countdownTimer: number | undefined

onMounted(() => {
  load()
  countdownTimer = window.setInterval(() => {
    now.value = Date.now()
  }, 1000)
})

onUnmounted(() => {
  if (countdownTimer !== undefined) {
    window.clearInterval(countdownTimer)
  }
})

async function load() {
  loading.value = true
  error.value = ''
  try {
    order.value = await fetchOrder(route.params.orderNo as string)
  } catch (e) {
    error.value = e instanceof Error ? e.message : '订单加载失败'
  } finally {
    loading.value = false
  }
}

const isPaid = computed(
  () =>
    !!order.value &&
    ['PENDING_SHIPMENT', 'PENDING_RECEIPT', 'COMPLETED', 'AFTER_SALE'].includes(
      order.value.status,
    ),
)
const isCancelled = computed(() => order.value?.status === 'CANCELLED')
const isRefunded = computed(() => order.value?.status === 'REFUNDED')

const remainingMs = computed(() => {
  const deadline = order.value?.cancelDeadline
  if (!deadline) return null
  return new Date(deadline).getTime() - now.value
})

const isExpired = computed(() => remainingMs.value !== null && remainingMs.value <= 0)

const countdownLabel = computed(() => {
  const remaining = remainingMs.value
  if (remaining === null) return '—'
  if (remaining <= 0) return '已超时'
  const totalSeconds = Math.ceil(remaining / 1000)
  const hours = Math.floor(totalSeconds / 3600)
  const minutes = Math.floor((totalSeconds % 3600) / 60)
  const seconds = totalSeconds % 60
  const pad = (value: number) => String(value).padStart(2, '0')
  return hours > 0 ? `${hours}:${pad(minutes)}:${pad(seconds)}` : `${pad(minutes)}:${pad(seconds)}`
})

async function pay(result: 'SUCCESS' | 'FAILURE') {
  if (!order.value || paying.value) return
  if (isExpired.value) {
    ElMessage.warning('支付时间已过，订单可能已取消，请刷新订单状态')
    return
  }
  paying.value = true
  try {
    order.value = await payOrder(order.value.orderNo, result)
    lastResult.value = result
    if (result === 'SUCCESS') {
      await cartStore.refresh()
      ElMessage.success('支付成功')
    } else {
      ElMessage.warning('支付失败，订单仍待支付，可重试')
    }
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '支付请求失败')
    await load()
  } finally {
    paying.value = false
  }
}

function goOrders() {
  router.push({ name: 'shop-orders' })
}

function goDetail() {
  if (order.value) {
    router.push({ name: 'shop-order-detail', params: { orderNo: order.value.orderNo } })
  }
}
</script>

<template>
  <div class="payment-page" v-loading="loading">
    <el-empty v-if="!loading && error" :description="error">
      <el-button type="primary" plain @click="goOrders">回到我的订单</el-button>
    </el-empty>

    <template v-else-if="order">
      <el-result
        v-if="isPaid"
        icon="success"
        title="支付成功"
        :sub-title="order.fulfillmentType === 'PICKUP'
          ? `订单 ${order.orderNo} 已支付，取餐码 ${order.pickupCode}，请按时到店取餐。`
          : `订单 ${order.orderNo} 已进入待发货，等待商家处理。`"
      >
        <template #extra>
          <el-button type="primary" @click="goDetail">查看订单详情</el-button>
          <el-button plain @click="router.push('/shops')">继续逛逛</el-button>
        </template>
      </el-result>

      <el-result
        v-else-if="isRefunded"
        icon="info"
        title="订单已退款"
        :sub-title="`订单 ${order.orderNo} 已完成退款，无需继续支付。`"
      >
        <template #extra>
          <el-button type="primary" @click="goDetail">查看订单详情</el-button>
          <el-button plain @click="goOrders">我的订单</el-button>
        </template>
      </el-result>

      <el-result
        v-else-if="isCancelled"
        icon="error"
        title="订单已取消"
        :sub-title="`订单 ${order.orderNo} 已取消，无法继续支付。`"
      >
        <template #extra>
          <el-button type="primary" @click="router.push('/shops')">重新选购</el-button>
          <el-button plain @click="goOrders">我的订单</el-button>
        </template>
      </el-result>

      <template v-else>
        <header class="page-heading">
          <div>
            <p class="eyebrow">PAYMENT</p>
            <h1>订单支付</h1>
            <p class="heading-sub">请确认订单信息并完成支付。</p>
          </div>
          <el-tag effect="plain" type="warning">{{ order.statusLabel }}</el-tag>
        </header>

        <section class="pay-card">
          <div class="pay-top">
            <div class="pay-icon">
              <el-icon :size="28"><Wallet /></el-icon>
            </div>
            <div class="pay-amount">
              <span>应付金额</span>
              <strong>{{ formatPrice(order.totalCents) }}</strong>
            </div>
            <div class="pay-meta">
              <span>订单号</span>
              <strong>{{ order.orderNo }}</strong>
              <span>{{ order.fulfillmentType === 'PICKUP' ? '自提时段' : '收货人' }}</span>
              <strong>
                {{ order.fulfillmentType === 'PICKUP'
                  ? order.pickupSlot
                  : `${order.receiver} · ${order.phone}` }}
              </strong>
              <template v-if="order.fulfillmentType === 'PICKUP'">
                <span>取餐码</span>
                <strong class="pickup-code">{{ order.pickupCode }}</strong>
              </template>
              <span>支付截止</span>
              <strong>{{ formatDateTime(order.cancelDeadline) }}</strong>
              <span>剩余时间</span>
              <strong :class="{ expired: isExpired }">{{ countdownLabel }}</strong>
            </div>
          </div>

          <div class="item-strip">
            <img
              v-for="item in order.items"
              :key="`${item.skuId}-${item.spuTitle}`"
              :src="item.mainImage"
              :alt="item.spuTitle"
            />
            <span>{{ order.items.map((item) => `${item.spuTitle} ×${item.quantity}`).join('，') }}</span>
          </div>

          <el-alert
            v-if="isExpired"
            type="error"
            :closable="false"
            show-icon
            class="pay-alert"
            title="支付时间已过，订单即将自动取消"
            description="请返回订单列表刷新状态；如订单已取消，请重新下单。"
          />

          <el-alert
            v-else-if="lastResult === 'FAILURE'"
            type="warning"
            :closable="false"
            show-icon
            class="pay-alert"
            title="上一次支付失败，订单仍在待支付状态，可以重试。"
          />

          <div class="pay-actions">
            <el-button
              type="primary"
              size="large"
              :loading="paying"
              :disabled="isExpired"
              @click="pay('SUCCESS')"
            >
              <el-icon><CircleCheck /></el-icon>
              确认支付
            </el-button>
            <el-button
              size="large"
              :loading="paying"
              :disabled="isExpired"
              @click="pay('FAILURE')"
            >
              支付遇到问题
            </el-button>
            <el-button text @click="goOrders">稍后再付</el-button>
          </div>

          <p class="pay-note">
            待支付订单超过支付时限将自动取消。
          </p>
        </section>
      </template>
    </template>
  </div>
</template>

<style scoped>
.payment-page {
  display: flex;
  flex-direction: column;
  gap: 24px;
  max-width: 880px;
  margin: 0 auto;
}

.page-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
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

.pay-card {
  padding: 28px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--line);
  border-radius: 20px;
}

.pay-top {
  display: grid;
  grid-template-columns: 62px 1fr 1.2fr;
  gap: 22px;
  align-items: center;
  padding-bottom: 22px;
  border-bottom: 1px solid var(--line);
}

.pay-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 58px;
  height: 58px;
  color: var(--brand);
  background: #e8f1ee;
  border-radius: 16px;
}

.pay-amount {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.pay-amount span,
.pay-meta span {
  font-size: 11px;
  letter-spacing: 0.06em;
  color: var(--muted);
}

.pay-meta .pickup-code {
  font-family: var(--mono);
  font-size: 18px;
  letter-spacing: 0.16em;
  color: var(--brand);
  font-variant-numeric: tabular-nums;
}

.pay-amount strong {
  font-size: 38px;
  line-height: 1;
  letter-spacing: -0.04em;
  color: var(--accent);
}

.pay-meta {
  display: grid;
  grid-template-columns: auto 1fr;
  gap: 6px 12px;
  font-size: 11px;
}

.pay-meta strong {
  overflow: hidden;
  font-size: 11px;
  font-weight: 500;
  text-align: right;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--ink);
}

.pay-meta strong.expired {
  color: #c0392b;
}

.item-strip {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 18px 0;
  font-size: 12px;
  color: var(--muted);
}

.item-strip img {
  width: 48px;
  height: 38px;
  object-fit: cover;
  border-radius: 7px;
  background: #e8e1d3;
}

.pay-alert {
  margin: 4px 0 18px;
}

.pay-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.pay-note {
  margin: 18px 0 0;
  font-size: 11px;
  color: #9a9587;
}

@media (max-width: 700px) {
  .pay-top {
    grid-template-columns: 52px 1fr;
  }

  .pay-meta {
    grid-column: 1 / -1;
  }

  .page-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .payment-page {
    padding-bottom: env(safe-area-inset-bottom);
  }

  .pay-card {
    padding: 18px;
    border-radius: 16px;
  }

  .pay-amount strong {
    font-size: 32px;
  }
}
</style>
