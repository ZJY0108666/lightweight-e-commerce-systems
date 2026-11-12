<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import ReviewImages from '../../components/ReviewImages.vue'
import { fetchAdminReviews, fetchReports, handleReport, hideReview } from '../../api/review'
import type { Review, ReviewReport, ReviewReportStatus } from '../../types'
import { formatDateTime } from '../../utils/format'

type TabKey = 'reviews' | 'reports'
type HiddenFilter = 'ALL' | 'VISIBLE' | 'HIDDEN'

const activeTab = ref<TabKey>('reviews')

const hiddenFilter = ref<HiddenFilter>('ALL')
const keyword = ref('')
const page = ref(1)
const total = ref(0)
const reviews = ref<Review[]>([])
const loading = ref(false)
const PAGE_SIZE = 10

const reportStatus = ref<ReviewReportStatus | ''>('PENDING')
const reportPage = ref(1)
const reportTotal = ref(0)
const reports = ref<ReviewReport[]>([])
const reportsLoading = ref(false)
const REPORT_PAGE_SIZE = 10

onMounted(() => {
  loadReviews()
  loadReports()
})

watch(hiddenFilter, () => {
  page.value = 1
  loadReviews()
})

watch(reportStatus, () => {
  reportPage.value = 1
  loadReports()
})

function hiddenValue(): boolean | null {
  if (hiddenFilter.value === 'VISIBLE') return false
  if (hiddenFilter.value === 'HIDDEN') return true
  return null
}

async function loadReviews() {
  loading.value = true
  try {
    const result = await fetchAdminReviews(
      hiddenValue(),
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

async function loadReports() {
  reportsLoading.value = true
  try {
    const result = await fetchReports(reportStatus.value, reportPage.value, REPORT_PAGE_SIZE)
    reports.value = result.items
    reportTotal.value = result.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '举报加载失败')
  } finally {
    reportsLoading.value = false
  }
}

function searchReviews() {
  page.value = 1
  loadReviews()
}

async function hide(review: Review) {
  try {
    const { value } = await ElMessageBox.prompt(
      `隐藏评价为终态，本期不支持恢复；该评价将不再展示且不计入平均分。请填写原因：`,
      '隐藏评价',
      {
        inputType: 'textarea',
        inputValidator: (input: string) => (input && input.trim() ? true : '隐藏原因不能为空'),
        confirmButtonText: '确认隐藏',
        cancelButtonText: '取消',
      },
    )
    await hideReview(review.id, value.trim())
    ElMessage.success('评价已隐藏，待处理举报同步处理')
    await Promise.all([loadReviews(), loadReports()])
  } catch (error) {
    if (error !== 'cancel' && error !== 'close' && error instanceof Error) {
      ElMessage.error(error.message)
    }
  }
}

async function processReport(report: ReviewReport, action: 'HIDE_REVIEW' | 'REJECT') {
  const actionLabel = action === 'HIDE_REVIEW' ? '隐藏评价' : '驳回举报'
  try {
    const { value } = await ElMessageBox.prompt(
      `确定${actionLabel}吗？处理结果会通知举报人并写入操作日志。请填写处理理由：`,
      actionLabel,
      {
        inputType: 'textarea',
        inputValidator: (input: string) => (input && input.trim() ? true : '处理理由不能为空'),
        confirmButtonText: actionLabel,
        cancelButtonText: '取消',
      },
    )
    await handleReport(report.id, action, value.trim())
    ElMessage.success(`已${actionLabel}`)
    await Promise.all([loadReports(), loadReviews()])
  } catch (error) {
    if (error !== 'cancel' && error !== 'close' && error instanceof Error) {
      ElMessage.error(error.message)
    }
  }
}

function reportStatusType(status: ReviewReportStatus): 'warning' | 'info' | 'danger' {
  if (status === 'PENDING') return 'warning'
  if (status === 'HIDDEN') return 'danger'
  return 'info'
}

function changeReviewPage(next: number) {
  page.value = next
  loadReviews()
}

function changeReportPage(next: number) {
  reportPage.value = next
  loadReports()
}
</script>

<template>
  <div class="reviews-admin">
    <header class="page-heading">
      <div>
        <p class="eyebrow">REVIEW GOVERNANCE</p>
        <h1>评价审核与举报处理</h1>
        <p class="heading-sub">
          管理员可隐藏违规评价、处理举报并通知举报人；不修改评价文字或评分，隐藏后不恢复。
        </p>
      </div>
    </header>

    <div class="tab-bar">
      <button type="button" :class="{ active: activeTab === 'reviews' }" @click="activeTab = 'reviews'">
        全量评价
      </button>
      <button type="button" :class="{ active: activeTab === 'reports' }" @click="activeTab = 'reports'">
        举报处理
      </button>
    </div>

    <template v-if="activeTab === 'reviews'">
      <div class="toolbar">
        <div class="filter-row">
          <el-input
            v-model="keyword"
            placeholder="搜索商品、评价内容、昵称或订单号"
            clearable
            @keyup.enter="searchReviews"
          >
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-select v-model="hiddenFilter" style="width: 150px">
            <el-option label="全部评价" value="ALL" />
            <el-option label="展示中" value="VISIBLE" />
            <el-option label="已隐藏" value="HIDDEN" />
          </el-select>
          <el-button plain @click="searchReviews">查询</el-button>
        </div>
        <el-button text :loading="loading" @click="loadReviews">
          <el-icon><Refresh /></el-icon>
          刷新
        </el-button>
      </div>

      <section class="panel" v-loading="loading">
        <el-empty v-if="!loading && reviews.length === 0" description="暂无评价" />
        <el-table v-else :data="reviews" row-key="id">
          <el-table-column label="商品 / 评价" min-width="300">
            <template #default="{ row }">
              <div class="review-cell">
                <img :src="row.mainImage" :alt="row.spuTitle" />
                <div>
                  <strong>{{ row.spuTitle }} · {{ row.skuName }}</strong>
                  <p>{{ row.content }}</p>
                  <ReviewImages v-if="row.images.length" :images="row.images" />
                  <span>{{ row.reviewerNickname }} · 订单 {{ row.orderNo }}</span>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="评分" width="100">
            <template #default="{ row }">
              <el-rate :model-value="row.rating" disabled size="small" />
            </template>
          </el-table-column>
          <el-table-column label="状态" width="120">
            <template #default="{ row }">
              <el-tag :type="row.hidden ? 'info' : 'success'" effect="plain">
                {{ row.hidden ? '已隐藏' : '展示中' }}
              </el-tag>
              <el-tooltip v-if="row.hiddenReason" :content="row.hiddenReason" placement="top">
                <span class="reason-link">原因</span>
              </el-tooltip>
            </template>
          </el-table-column>
          <el-table-column label="举报数" width="90">
            <template #default="{ row }">
              <span :class="{ 'pending-count': row.pendingReportCount > 0 }">
                {{ row.pendingReportCount }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="发布时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="110" fixed="right">
            <template #default="{ row }">
              <el-button v-if="!row.hidden" text size="small" type="danger" @click="hide(row as Review)">
                隐藏评价
              </el-button>
              <span v-else class="readonly-note">终态</span>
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
            @current-change="changeReviewPage"
          />
        </div>
      </section>
    </template>

    <template v-else>
      <div class="toolbar">
        <div class="filter-row">
          <el-select v-model="reportStatus" style="width: 160px">
            <el-option label="待处理" value="PENDING" />
            <el-option label="全部举报" value="" />
            <el-option label="已隐藏评价" value="HIDDEN" />
            <el-option label="已驳回" value="REJECTED" />
          </el-select>
          <el-button text :loading="reportsLoading" @click="loadReports">
            <el-icon><Refresh /></el-icon>
            刷新
          </el-button>
        </div>
      </div>

      <section class="panel" v-loading="reportsLoading">
        <el-empty v-if="!reportsLoading && reports.length === 0" description="暂无举报记录" />
        <el-table v-else :data="reports" row-key="id">
          <el-table-column label="被举报评价" min-width="280">
            <template #default="{ row }">
              <div class="report-cell">
                <strong>{{ row.spuTitle }}</strong>
                <p>{{ row.reviewContent }}</p>
                <span>评价人 {{ row.reviewerNickname }} · {{ row.rating }} 星</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="举报信息" min-width="220">
            <template #default="{ row }">
              <div class="report-cell">
                <span>举报人 {{ row.reporterNickname }}</span>
                <p>{{ row.reason }}</p>
                <span>{{ formatDateTime(row.createdAt) }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="处理状态" width="130">
            <template #default="{ row }">
              <el-tag :type="reportStatusType(row.status)" effect="plain">{{ row.statusLabel }}</el-tag>
              <div v-if="row.handleReason" class="handle-reason">{{ row.handleReason }}</div>
            </template>
          </el-table-column>
          <el-table-column label="评价当前" width="100">
            <template #default="{ row }">
              <el-tag :type="row.reviewHidden ? 'info' : 'success'" size="small" effect="plain">
                {{ row.reviewHidden ? '已隐藏' : '展示中' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="190" fixed="right">
            <template #default="{ row }">
              <template v-if="row.status === 'PENDING'">
                <el-button text size="small" type="danger" @click="processReport(row as ReviewReport, 'HIDE_REVIEW')">
                  隐藏评价
                </el-button>
                <el-button text size="small" @click="processReport(row as ReviewReport, 'REJECT')">
                  驳回举报
                </el-button>
              </template>
              <span v-else class="readonly-note">已处理</span>
            </template>
          </el-table-column>
        </el-table>

        <div v-if="reportTotal > REPORT_PAGE_SIZE" class="pagination">
          <el-pagination
            background
            layout="prev, pager, next"
            :page-size="REPORT_PAGE_SIZE"
            :total="reportTotal"
            :current-page="reportPage"
            @current-change="changeReportPage"
          />
        </div>
      </section>
    </template>
  </div>
</template>

<style scoped>
.reviews-admin {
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
  width: 300px;
}

.panel {
  padding: 20px;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.review-cell {
  display: flex;
  gap: 12px;
}

.review-cell img {
  width: 58px;
  height: 48px;
  object-fit: cover;
  border-radius: 8px;
  background: #e8e1d3;
}

.review-cell div {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.review-cell strong {
  font-size: 12px;
}

.review-cell p {
  display: -webkit-box;
  overflow: hidden;
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.review-cell span,
.report-cell span {
  font-size: 10px;
  color: var(--muted);
}

.reason-link {
  margin-left: 4px;
  font-size: 10px;
  color: #b44935;
  cursor: help;
}

.pending-count {
  font-weight: 700;
  color: #b44935;
}

.report-cell {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.report-cell strong {
  font-size: 12px;
}

.report-cell p {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--ink);
}

.handle-reason {
  margin-top: 4px;
  font-size: 10px;
  color: var(--muted);
}

.readonly-note {
  font-size: 10px;
  color: #9a9587;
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
