<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import ReviewImages from '../ReviewImages.vue'
import { fetchMyReviews } from '../../api/review'
import type { Review } from '../../types'
import { formatDateTime } from '../../utils/format'
import { shopProductPath } from '../../utils/shopRoute'

const props = defineProps<{
  active: boolean
}>()

const router = useRouter()

const myReviews = ref<Review[]>([])
const myReviewsTotal = ref(0)
const myReviewsPage = ref(1)
const myReviewsLoading = ref(false)
const REVIEW_PAGE_SIZE = 5

async function loadMyReviews() {
  myReviewsLoading.value = true
  try {
    const result = await fetchMyReviews(myReviewsPage.value, REVIEW_PAGE_SIZE)
    myReviews.value = result.items
    myReviewsTotal.value = result.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '评价加载失败')
  } finally {
    myReviewsLoading.value = false
  }
}

function changeReviewPage(next: number) {
  myReviewsPage.value = next
  loadMyReviews()
}

watch(
  () => props.active,
  (isActive) => {
    if (isActive) {
      myReviewsPage.value = 1
      loadMyReviews()
    }
  },
  { immediate: true },
)
</script>

<template>
  <section class="panel" v-loading="myReviewsLoading">
    <div class="panel-heading">
      <div>
        <p class="eyebrow">MY REVIEWS</p>
        <h2>我的评价</h2>
      </div>
      <span class="count-note">{{ myReviewsTotal }} 条</span>
    </div>

    <el-empty v-if="!myReviewsLoading && myReviews.length === 0" description="还没有发表过评价">
      <el-button type="primary" plain @click="router.push('/shop/orders')">去订单评价</el-button>
    </el-empty>

    <div v-else class="my-review-list">
      <article v-for="review in myReviews" :key="review.id" class="my-review-card">
        <div class="my-review-head">
          <img :src="review.mainImage" :alt="review.spuTitle" />
          <div class="my-review-title">
            <strong>{{ review.spuTitle }}</strong>
            <span>{{ review.shopName || `店铺 #${review.shopId}` }} · {{ review.skuName }} · 订单 {{ review.orderNo }}</span>
            <span>{{ formatDateTime(review.createdAt) }}</span>
          </div>
          <div class="my-review-rating">
            <el-rate :model-value="review.rating" disabled />
            <el-tag v-if="review.hidden" type="danger" size="small" effect="plain">
              已被平台隐藏
            </el-tag>
          </div>
        </div>
        <p class="my-review-content">{{ review.content }}</p>
        <ReviewImages v-if="review.images.length" :images="review.images" />
        <p v-if="review.hidden && review.hiddenReason" class="my-review-note">
          隐藏原因：{{ review.hiddenReason }}
        </p>
        <div v-if="review.reply" class="my-review-reply">
          <span>商家回复</span>
          <p>{{ review.reply.content }}</p>
        </div>
        <div class="my-review-actions">
          <el-button text size="small" @click="router.push(shopProductPath(review.shopId, review.spuId))">
            查看商品
          </el-button>
          <el-button
            text
            size="small"
            @click="router.push({ name: 'shop-order-detail', params: { orderNo: review.orderNo } })"
          >
            查看订单
          </el-button>
        </div>
      </article>
    </div>

    <div v-if="myReviewsTotal > REVIEW_PAGE_SIZE" class="pagination">
      <el-pagination
        background
        layout="prev, pager, next"
        :page-size="REVIEW_PAGE_SIZE"
        :total="myReviewsTotal"
        :current-page="myReviewsPage"
        @current-change="changeReviewPage"
      />
    </div>
  </section>
</template>

<style scoped>
.panel {
  padding: 26px;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.eyebrow {
  margin: 0 0 9px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.panel-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 20px;
}

.panel-heading h2 {
  margin: 0;
  font-size: 20px;
}

.count-note {
  font-size: 12px;
  color: var(--muted);
}

.my-review-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.my-review-card {
  padding: 16px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 12px;
}

.my-review-head {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.my-review-head img {
  width: 64px;
  height: 52px;
  object-fit: cover;
  border-radius: 8px;
  background: #e8e1d3;
}

.my-review-title {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 3px;
}

.my-review-title strong {
  font-size: 13px;
}

.my-review-title span {
  font-size: 11px;
  color: var(--muted);
}

.my-review-rating {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
}

.my-review-content {
  margin: 12px 0 0;
  font-size: 13px;
  line-height: 1.7;
  color: var(--ink);
}

.my-review-note {
  margin: 8px 0 0;
  font-size: 11px;
  color: #c0392b;
}

.my-review-reply {
  margin-top: 10px;
  padding: 10px 12px;
  font-size: 12px;
  background: #eef4f1;
  border-radius: 8px;
}

.my-review-reply span {
  font-size: 11px;
  font-weight: 600;
  color: var(--brand);
}

.my-review-reply p {
  margin: 4px 0 0;
  line-height: 1.6;
  color: var(--muted);
}

.my-review-actions {
  display: flex;
  justify-content: flex-end;
  gap: 2px;
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px solid var(--line);
}

.pagination {
  display: flex;
  justify-content: center;
  padding-top: 16px;
}

@media (max-width: 560px) {
  .my-review-head {
    flex-wrap: wrap;
  }

  .my-review-rating {
    flex-direction: row;
    align-items: center;
    width: 100%;
    justify-content: space-between;
  }
}
</style>
