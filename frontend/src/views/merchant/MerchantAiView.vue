<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import {
  ChatDotRound,
  CopyDocument,
  MagicStick,
  Promotion,
  Refresh,
  Sunny,
  TrendCharts,
} from '@element-plus/icons-vue'
import { fetchAiDailyBrief, fetchAiPoster, generateReviewReply } from '../../api/ai'
import type { AiDailyBrief, AiPoster, AiReviewInsight } from '../../types'
import { formatDateTime, formatPrice } from '../../utils/format'

function isoDate(date: Date): string {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

const selectedDate = ref(isoDate(new Date()))
const brief = ref<AiDailyBrief | null>(null)
const poster = ref<AiPoster | null>(null)
const loading = ref(false)

const replyVisible = ref(false)
const replyLoading = ref(false)
const currentReview = ref<AiReviewInsight | null>(null)
const replyDraft = ref('')

onMounted(() => load(false))
watch(selectedDate, () => load(false))

async function load(manual = false) {
  if (loading.value) return
  loading.value = true
  try {
    const [briefData, posterData] = await Promise.all([
      fetchAiDailyBrief(selectedDate.value),
      fetchAiPoster(selectedDate.value).catch(() => null),
    ])
    brief.value = briefData
    poster.value = posterData
    if (manual) {
      ElMessage.success('已刷新今日经营简报')
    }
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : 'AI 店长加载失败')
  } finally {
    loading.value = false
  }
}

async function openReply(review: AiReviewInsight, preserveDraft = false) {
  if (replyLoading.value) return
  currentReview.value = review
  if (!preserveDraft) {
    replyDraft.value = ''
  }
  replyVisible.value = true
  replyLoading.value = true
  try {
    const result = await generateReviewReply(review.id)
    replyDraft.value = result.draft
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '生成回复失败')
  } finally {
    replyLoading.value = false
  }
}

function regenerateReply() {
  if (currentReview.value) {
    openReply(currentReview.value, true)
  }
}

function confidenceLabel(value: string): string {
  return value === 'HIGH' ? '高置信' : value === 'MEDIUM' ? '中置信' : '低置信'
}

function confidenceType(value: string): 'success' | 'warning' | 'info' {
  return value === 'HIGH' ? 'success' : value === 'MEDIUM' ? 'warning' : 'info'
}

async function copyText(text: string) {
  if (!text) return
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制')
  } catch {
    ElMessage.warning('复制失败，请手动选择文本')
  }
}
</script>

<template>
  <div class="ai-page" v-loading="loading">
    <header class="page-heading">
      <div>
        <p class="eyebrow">AI STORE MANAGER</p>
        <h1>AI 店长</h1>
        <p class="heading-sub">
          用今天的订单、菜单、库存和评价，给出一份能直接执行的经营简报。未配置大模型时使用规则洞察。
        </p>
      </div>
      <div class="heading-actions">
        <el-date-picker
          v-model="selectedDate"
          type="date"
          value-format="YYYY-MM-DD"
          :clearable="false"
          style="width: 150px"
        />
        <el-button text :loading="loading" aria-label="刷新" @click="load(true)">
          <el-icon><Refresh /></el-icon>
        </el-button>
      </div>
    </header>

    <template v-if="brief">
      <section class="brief-card">
        <div class="brief-head">
          <div class="brief-icon"><el-icon :size="24"><MagicStick /></el-icon></div>
          <div>
            <p class="eyebrow">DAILY BRIEF · {{ brief.date }}</p>
            <h2>今日经营简报</h2>
          </div>
          <el-tag :type="brief.aiPolished ? 'success' : 'info'" effect="plain">
            {{ brief.aiPolished ? 'AI 润色' : '规则洞察' }}
          </el-tag>
        </div>
        <p class="brief-summary">{{ brief.summary }}</p>
        <div class="brief-metrics">
          <div><span>今日订单</span><strong>{{ brief.todayOrders }}</strong><small>昨天 {{ brief.yesterdayOrders }}</small></div>
          <div><span>今日成交</span><strong>{{ formatPrice(brief.todayRevenueCents) }}</strong><small>昨天 {{ formatPrice(brief.yesterdayRevenueCents) }}</small></div>
          <div><span>今日已售</span><strong>{{ brief.soldPortions }}</strong><small>菜单 {{ brief.menuItems }} 款</small></div>
          <div><span>订阅备餐</span><strong>{{ brief.subscriptionPortions }}</strong><small>到店自提</small></div>
          <div><span>低库存</span><strong>{{ brief.lowStockCount }}</strong><small>≤5 件</small></div>
          <div><span>低分评价</span><strong>{{ brief.negativeReviews }}</strong><small>均分 {{ brief.averageRating }}</small></div>
        </div>
      </section>

      <div class="ai-grid">
        <section class="panel">
          <div class="panel-heading">
            <div>
              <p class="eyebrow">PREP FORECAST</p>
              <h2>备货建议</h2>
            </div>
            <el-icon class="panel-icon"><TrendCharts /></el-icon>
          </div>
          <el-empty v-if="!brief.prepSuggestions.length" description="今日菜单还没有发布" :image-size="70" />
          <div v-else class="prep-list">
            <div v-for="item in brief.prepSuggestions" :key="item.spuId" class="prep-row">
              <div class="prep-name">
                <strong>{{ item.title }}</strong>
                <div class="prep-meta">
                  <span>{{ item.salesDays }} 天有售 · 均 {{ item.avgDailyPortions }} 份/天 · 订阅 {{ item.subscriptionPortions }} 份</span>
                  <el-tag :type="confidenceType(item.confidence)" size="small" effect="plain">
                    {{ confidenceLabel(item.confidence) }}
                  </el-tag>
                </div>
              </div>
              <div class="prep-bar">
                <span :style="{ width: `${Math.min(100, (item.suggestedPortions / Math.max(1, item.suggestedPortions + 10)) * 100)}%` }"></span>
              </div>
              <div class="prep-value">
                <strong>{{ item.suggestedPortions }}</strong>
                <span>建议备餐</span>
              </div>
            </div>
          </div>
        </section>

        <section class="panel">
          <div class="panel-heading">
            <div>
              <p class="eyebrow">BEST SELLERS</p>
              <h2>近14天热销</h2>
            </div>
            <el-icon class="panel-icon"><Sunny /></el-icon>
          </div>
          <el-empty v-if="!brief.topItems.length" description="还没有成交数据" :image-size="70" />
          <ol v-else class="top-list">
            <li v-for="(item, index) in brief.topItems" :key="item.title">
              <span class="top-rank">{{ index + 1 }}</span>
              <span class="top-name">{{ item.title }}</span>
              <span class="top-qty">{{ item.quantity }} 份</span>
              <strong>{{ formatPrice(item.revenueCents) }}</strong>
            </li>
          </ol>
        </section>
      </div>

      <section class="panel">
        <div class="panel-heading">
          <div>
            <p class="eyebrow">REVIEW PRIORITY</p>
            <h2>优先回复的评价</h2>
          </div>
          <el-icon class="panel-icon"><ChatDotRound /></el-icon>
        </div>
        <el-empty v-if="!brief.priorityReviews.length" description="近 14 天没有低分评价" :image-size="70" />
        <div v-else class="review-list">
          <article v-for="review in brief.priorityReviews" :key="review.id" class="review-row">
            <div class="review-main">
              <div class="review-title">
                <strong>{{ review.spuTitle }}</strong>
                <el-rate :model-value="review.rating" disabled size="small" />
              </div>
              <p>{{ review.content }}</p>
              <span>{{ formatDateTime(review.createdAt) }}</span>
            </div>
            <el-button plain size="small" @click="openReply(review)">
              <el-icon><MagicStick /></el-icon>
              AI 写回复
            </el-button>
          </article>
        </div>
      </section>

      <section v-if="poster" class="panel poster-panel">
        <div class="panel-heading">
          <div>
            <p class="eyebrow">SHARE CARD</p>
            <h2>今日菜单海报文案</h2>
          </div>
          <div class="poster-actions">
            <el-tag :type="poster.aiPolished ? 'success' : 'info'" effect="plain">
              {{ poster.aiPolished ? 'AI 润色' : '规则生成' }}
            </el-tag>
            <el-button plain size="small" @click="copyText(poster.copyText)">
              <el-icon><CopyDocument /></el-icon>
              复制文案
            </el-button>
          </div>
        </div>
        <div class="poster-preview">
          <div class="poster-head">
            <el-icon :size="20"><Promotion /></el-icon>
            <strong>{{ poster.title }}</strong>
          </div>
          <p v-for="line in poster.lines" :key="line">{{ line }}</p>
          <p v-if="poster.aiPolished" class="poster-ai-copy">{{ poster.copyText }}</p>
        </div>
      </section>
    </template>

    <el-dialog v-model="replyVisible" title="AI 回复草稿" width="560px" destroy-on-close>
      <div v-if="currentReview" class="reply-review">
        <strong>{{ currentReview.spuTitle }}</strong>
        <el-rate :model-value="currentReview.rating" disabled size="small" />
        <p>{{ currentReview.content }}</p>
      </div>
      <div v-loading="replyLoading">
        <el-input v-model="replyDraft" type="textarea" :rows="5" maxlength="300" show-word-limit />
      </div>
      <template #footer>
        <el-button @click="replyVisible = false">关闭</el-button>
        <el-button plain :loading="replyLoading" @click="regenerateReply">
          重新生成
        </el-button>
        <el-button type="primary" @click="copyText(replyDraft)">复制回复</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.ai-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.page-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  flex-wrap: wrap;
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
  max-width: 760px;
  margin: 12px 0 0;
  font-size: 13px;
  color: var(--muted);
}

.heading-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.brief-card {
  padding: 24px;
  color: #f6f1e6;
  background:
    radial-gradient(circle at 90% 8%, rgba(232, 178, 122, 0.32), transparent 34%),
    linear-gradient(145deg, #133f35, #1b5748 58%, #164537);
  border-radius: 20px;
}

.brief-head {
  display: flex;
  align-items: center;
  gap: 12px;
}

.brief-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 46px;
  height: 46px;
  color: #133f35;
  background: #e0b07e;
  border-radius: 14px;
}

.brief-head h2 {
  margin: 0;
  font-size: 22px;
}

.brief-head .eyebrow {
  color: rgba(246, 241, 230, 0.64);
}

.brief-head .el-tag {
  margin-left: auto;
}

.brief-summary {
  margin: 16px 0 18px;
  font-size: 14px;
  line-height: 1.9;
  color: rgba(246, 241, 230, 0.9);
}

.brief-metrics {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 10px;
}

.brief-metrics div {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 12px;
  background: rgba(255, 255, 255, 0.08);
  border: 1px solid rgba(255, 255, 255, 0.12);
  border-radius: 10px;
}

.brief-metrics span,
.brief-metrics small {
  font-size: 10px;
  color: rgba(246, 241, 230, 0.64);
}

.brief-metrics strong {
  font-size: 22px;
  letter-spacing: -0.02em;
}

.ai-grid {
  display: grid;
  grid-template-columns: 1.2fr 0.8fr;
  gap: 16px;
}

.panel {
  padding: 20px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--line);
  border-radius: 16px;
}

.panel-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
}

.panel-heading h2 {
  margin: 0;
  font-size: 20px;
}

.panel-icon {
  font-size: 20px;
  color: var(--accent);
}

.prep-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.prep-row {
  display: grid;
  grid-template-columns: 1.4fr 1fr 90px;
  gap: 12px;
  align-items: center;
}

.prep-name {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.prep-name strong {
  font-size: 12px;
}

.prep-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 5px;
}

.prep-name span,
.prep-value span {
  font-size: 10px;
  color: var(--muted);
}

.prep-bar {
  height: 7px;
  overflow: hidden;
  background: #ece7dc;
  border-radius: 999px;
}

.prep-bar span {
  display: block;
  height: 100%;
  background: linear-gradient(90deg, var(--brand), #7fb3a2);
  border-radius: 999px;
}

.prep-value {
  display: flex;
  align-items: baseline;
  justify-content: flex-end;
  gap: 4px;
}

.prep-value strong {
  font-size: 20px;
  color: var(--accent);
}

.top-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.top-list li {
  display: grid;
  grid-template-columns: 24px 1fr 60px 80px;
  gap: 8px;
  align-items: center;
  padding: 8px 0;
  font-size: 12px;
  border-bottom: 1px solid var(--line);
}

.top-list li:last-child {
  border-bottom: 0;
}

.top-rank {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  font-size: 10px;
  color: var(--brand);
  background: #e8f1ee;
  border-radius: 50%;
}

.top-qty {
  color: var(--muted);
}

.top-list strong {
  text-align: right;
  color: var(--accent);
}

.review-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.review-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 12px 0;
  border-bottom: 1px solid var(--line);
}

.review-row:last-child {
  border-bottom: 0;
}

.review-main {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.review-title {
  display: flex;
  align-items: center;
  gap: 8px;
}

.review-title strong {
  font-size: 12px;
}

.review-main p {
  margin: 0;
  font-size: 12px;
  color: var(--ink);
}

.review-main > span {
  font-size: 10px;
  color: var(--muted);
}

.poster-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.poster-preview {
  padding: 18px;
  background: #fbfaf6;
  border: 1px dashed var(--line);
  border-radius: 12px;
}

.poster-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}

.poster-head strong {
  font-size: 16px;
}

.poster-preview p {
  margin: 4px 0;
  font-size: 12px;
  color: var(--ink);
}

.poster-ai-copy {
  margin-top: 12px !important;
  padding-top: 10px;
  font-size: 11px !important;
  line-height: 1.7;
  color: var(--muted) !important;
  white-space: pre-line;
  border-top: 1px dashed var(--line);
}

.reply-review {
  padding: 12px;
  margin-bottom: 12px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 10px;
}

.reply-review p {
  margin: 6px 0 0;
  font-size: 12px;
  line-height: 1.7;
  color: var(--muted);
}

@media (max-width: 1100px) {
  .brief-metrics {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .ai-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .brief-metrics {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .prep-row {
    grid-template-columns: 1fr 70px;
  }

  .prep-bar {
    display: none;
  }
}
</style>
