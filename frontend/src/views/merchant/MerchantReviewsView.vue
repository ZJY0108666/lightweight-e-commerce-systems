<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import { fetchMerchantOverview } from '../../api/merchantCatalog'
import { fetchMerchantReviews, replyReview } from '../../api/review'
import type { MerchantOverview, Review } from '../../types'
import { formatDateTime, formatPrice } from '../../utils/format'

const overview = ref<MerchantOverview | null>(null)
const replyStatus = ref('')
const keyword = ref('')
const reviews = ref<Review[]>([])
const total = ref(0)
const page = ref(1)
const loading = ref(false)
const PAGE_SIZE = 10

const dialogVisible = ref(false)
const replying = ref(false)
const current = ref<Review | null>(null)
const replyContent = ref('')

const replyOptions = [
  { value: '', label: '全部评价' },
  { value: 'UNREPLIED', label: '待回复' },
  { value: 'REPLIED', label: '已回复' },
]

onMounted(() => {
  loadOverview()
  load()
})

watch(replyStatus, () => {
  page.value = 1
  load()
})

async function loadOverview() {
  try {
    overview.value = await fetchMerchantOverview()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '经营概览加载失败')
  }
}

async function load() {
  loading.value = true
  try {
    const result = await fetchMerchantReviews(
      replyStatus.value,
      keyword.value.trim(),
      page.value,
      PAGE_SIZE,
    )
    reviews.value = result.items
    total.value = result.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '评价加载失败')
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

function openReply(review: Review) {
  current.value = review
  replyContent.value = ''
  dialogVisible.value = true
}

async function submitReply() {
  if (!current.value) return
  const content = replyContent.value.trim()
  if (!content) {
    ElMessage.warning('请填写回复内容')
    return
  }
  replying.value = true
  try {
    await replyReview(current.value.id, content)
    ElMessage.success('回复已发布')
    dialogVisible.value = false
    await Promise.all([load(), loadOverview()])
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '回复失败')
  } finally {
    replying.value = false
  }
}
</script>

<template>
  <div class="reviews-page">
    <header class="page-heading">
      <div>
        <p class="eyebrow">REVIEWS & INSIGHTS</p>
        <h1>评价与经营</h1>
        <p class="heading-sub">查看本店评价并回复；不能删除、修改或隐藏评价，隐藏由平台管理员执行。</p>
      </div>
      <el-button text :loading="loading" @click="load">
        <el-icon><Refresh /></el-icon>
        刷新
      </el-button>
    </header>

    <section v-if="overview" class="overview-grid">
      <article class="overview-card accent">
        <span>成交金额（已支付未退款）</span>
        <strong>{{ formatPrice(overview.revenueCents) }}</strong>
      </article>
      <article class="overview-card">
        <span>本店订单</span>
        <strong>{{ overview.totalOrders }}</strong>
        <small>待发货 {{ overview.pendingShipmentOrders }} · 待收货 {{ overview.pendingReceiptOrders }}</small>
      </article>
      <article class="overview-card">
        <span>进行中售后</span>
        <strong>{{ overview.activeAfterSales }}</strong>
        <small>已完成 {{ overview.completedOrders }} · 已退款 {{ overview.refundedOrders }}</small>
      </article>
      <article class="overview-card">
        <span>评价 / 待回复</span>
        <strong>{{ overview.totalReviews }} / {{ overview.unrepliedReviews }}</strong>
        <small>每条评价只能回复一次</small>
      </article>
    </section>

    <div class="toolbar">
      <div class="status-tabs">
        <button
          v-for="option in replyOptions"
          :key="option.value"
          type="button"
          class="status-chip"
          :class="{ active: replyStatus === option.value }"
          @click="replyStatus = option.value"
        >
          {{ option.label }}
        </button>
      </div>
      <div class="search-box">
        <el-input
          v-model="keyword"
          placeholder="搜索商品或评价内容"
          clearable
          @keyup.enter="search"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button plain @click="search">搜索</el-button>
      </div>
    </div>

    <div v-loading="loading" class="review-list">
      <el-empty v-if="!loading && reviews.length === 0" description="暂无评价" />

      <article v-for="review in reviews" :key="review.id" class="review-card">
        <header class="review-head">
          <div class="review-product">
            <img :src="review.mainImage" :alt="review.spuTitle" />
            <div>
              <strong>{{ review.spuTitle }}</strong>
              <span>{{ review.skuName }} · 订单 {{ review.orderNo }}</span>
            </div>
          </div>
          <div class="review-meta">
            <el-tag v-if="review.hidden" type="info" size="small" effect="plain">已被平台隐藏</el-tag>
            <el-tag v-else-if="review.reply" type="success" size="small" effect="plain">已回复</el-tag>
            <el-tag v-else type="warning" size="small" effect="plain">待回复</el-tag>
            <span>{{ formatDateTime(review.createdAt) }}</span>
          </div>
        </header>

        <div class="review-body">
          <div class="reviewer-line">
            <strong>{{ review.reviewerNickname }}</strong>
            <el-rate :model-value="review.rating" disabled size="small" />
            <span class="rating-text">{{ review.rating }} 星</span>
          </div>
          <p class="review-content">{{ review.content }}</p>

          <div v-if="review.reply" class="reply-box">
            <span class="reply-label">本店回复</span>
            <p>{{ review.reply.content }}</p>
            <time>{{ formatDateTime(review.reply.createdAt) }}</time>
          </div>

          <div v-if="review.hiddenReason" class="hidden-note">
            平台隐藏原因：{{ review.hiddenReason }}
          </div>

          <footer class="review-actions">
            <el-button
              v-if="!review.reply && !review.hidden"
              type="primary"
              plain
              size="small"
              @click="openReply(review)"
            >
              回复评价
            </el-button>
            <span v-else-if="review.hidden" class="action-note">评价已隐藏，不能回复</span>
            <span v-else class="action-note">每条评价只能回复一次</span>
          </footer>
        </div>
      </article>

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

    <el-dialog v-model="dialogVisible" title="回复评价" width="460px" destroy-on-close>
      <div v-if="current" class="reply-target">
        <span>评价内容</span>
        <p>{{ current.content }}</p>
      </div>
      <el-form label-position="top">
        <el-form-item label="回复内容">
          <el-input
            v-model="replyContent"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            placeholder="感谢反馈，我们会继续改进"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="replying" @click="submitReply">发布回复</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.reviews-page {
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

.overview-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.overview-card {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 18px;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 14px;
}

.overview-card.accent {
  color: #f6f1e6;
  background: var(--brand);
  border-color: var(--brand);
}

.overview-card span {
  font-size: 11px;
  color: var(--muted);
}

.overview-card.accent span,
.overview-card.accent small {
  color: rgba(246, 241, 230, 0.74);
}

.overview-card strong {
  font-size: 26px;
  letter-spacing: -0.02em;
}

.overview-card small {
  font-size: 10px;
  color: #9a9587;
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
  width: 250px;
}

.review-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-height: 180px;
}

.review-card {
  overflow: hidden;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--line);
  border-radius: 16px;
}

.review-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 13px 18px;
  background: rgba(246, 243, 234, 0.6);
  border-bottom: 1px solid var(--line);
}

.review-product {
  display: flex;
  align-items: center;
  gap: 12px;
}

.review-product img {
  width: 54px;
  height: 44px;
  object-fit: cover;
  border-radius: 8px;
  background: #e8e1d3;
}

.review-product div {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.review-product strong {
  font-size: 13px;
}

.review-product span {
  font-size: 10px;
  color: var(--muted);
}

.review-meta {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 10px;
  color: #9a9587;
}

.review-body {
  padding: 15px 18px;
}

.reviewer-line {
  display: flex;
  align-items: center;
  gap: 10px;
}

.reviewer-line strong {
  font-size: 12px;
}

.rating-text {
  font-size: 10px;
  color: var(--muted);
}

.review-content {
  margin: 10px 0 0;
  font-size: 13px;
  line-height: 1.8;
}

.reply-box {
  margin-top: 12px;
  padding: 12px 14px;
  background: #f1f8f5;
  border-left: 3px solid var(--brand);
  border-radius: 8px;
}

.reply-label {
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.08em;
  color: var(--brand);
}

.reply-box p {
  margin: 6px 0 4px;
  font-size: 12px;
  line-height: 1.7;
  color: var(--muted);
}

.reply-box time {
  font-size: 10px;
  color: #9a9587;
}

.hidden-note {
  margin-top: 10px;
  padding: 8px 10px;
  font-size: 11px;
  color: #b44935;
  background: #fbeeeb;
  border-radius: 8px;
}

.review-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 10px;
}

.action-note {
  font-size: 10px;
  color: #9a9587;
}

.pagination {
  display: flex;
  justify-content: center;
  padding-top: 6px;
}

.reply-target {
  margin-bottom: 16px;
  padding: 12px;
  font-size: 11px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 10px;
}

.reply-target span {
  color: var(--muted);
}

.reply-target p {
  margin: 6px 0 0;
  font-size: 12px;
  line-height: 1.7;
}

@media (max-width: 1000px) {
  .overview-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .page-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .overview-grid {
    grid-template-columns: 1fr;
  }

  .search-box {
    width: 100%;
  }

  .search-box .el-input {
    flex: 1;
    width: auto;
  }

  .review-head {
    align-items: flex-start;
    flex-direction: column;
  }
}
</style>
