<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, ShoppingCart, Star, StarFilled } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import ReviewImages from '../../components/ReviewImages.vue'
import SafeImage from '../../components/SafeImage.vue'
import { fetchProduct } from '../../api/catalog'
import { addCart } from '../../api/cart'
import { addFavorite, fetchFavorites, removeFavorite } from '../../api/favorite'
import { fetchProductReviews, reportReview } from '../../api/review'
import { useAuthStore } from '../../stores/auth'
import { useCartStore } from '../../stores/cart'
import { useHealthStore } from '../../stores/health'
import type { ProductDetail, ProductReviews, Review, SkuInfo } from '../../types'
import { formatDateTime, formatPrice } from '../../utils/format'
import { dietLabels, goalLabels, splitTags } from '../../utils/food'
import { matchDishHealth } from '../../utils/healthMatch'
import { shopProductsPath } from '../../utils/shopRoute'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const cart = useCartStore()
const health = useHealthStore()
const shopId = computed(() => String(route.params.shopId ?? ''))
const productsPath = computed(() => shopProductsPath(shopId.value))

const product = ref<ProductDetail | null>(null)
const loading = ref(true)
const error = ref('')
const selectedSkuId = ref<number | null>(null)
const quantity = ref(1)
const favorite = ref(false)
const addLoading = ref(false)
const favoriteLoading = ref(false)

const reviews = ref<ProductReviews | null>(null)
const reviewPage = ref(1)
const reviewsLoading = ref(false)
const REVIEW_PAGE_SIZE = 5

const currentSku = computed<SkuInfo | undefined>(() =>
  product.value?.skus.find((sku) => sku.id === selectedSkuId.value),
)

const canBuy = computed(
  () => !!currentSku.value && currentSku.value.stock >= quantity.value && quantity.value > 0,
)

const healthMatch = computed(() =>
  product.value
    ? matchDishHealth(product.value, health.profile)
    : { matchedGoal: false, matchedAllergens: [] },
)

onMounted(load)
watch(() => [route.params.shopId, route.params.id], load)

async function load() {
  loading.value = true
  error.value = ''
  try {
    product.value = await fetchProduct(shopId.value, route.params.id as string)
    const firstSku = product.value.skus.find((sku) => sku.stock > 0) ?? product.value.skus[0]
    selectedSkuId.value = firstSku?.id ?? null
    quantity.value = 1
    favorite.value = false
    if (auth.user?.role === 'CONSUMER') {
      try {
        const favorites = await fetchFavorites()
        favorite.value = favorites.some((item) => item.id === product.value?.id)
      } catch {
        // 收藏状态失败不影响商品本身展示
      }
    }
    await loadReviews(1)
  } catch (e) {
    error.value = e instanceof Error ? e.message : '商品加载失败'
  } finally {
    loading.value = false
  }
}

async function loadReviews(page: number) {
  if (!product.value) return
  reviewsLoading.value = true
  try {
    reviews.value = await fetchProductReviews(shopId.value, product.value.id, page, REVIEW_PAGE_SIZE)
    reviewPage.value = page
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '评价加载失败')
  } finally {
    reviewsLoading.value = false
  }
}

async function report(review: Review) {
  if (!auth.user) {
    ElMessage.warning('请先登录后再举报')
    await router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  if (auth.user.role !== 'CONSUMER') {
    ElMessage.warning('只有消费者可以举报评价')
    return
  }
  try {
    const { value } = await ElMessageBox.prompt('请填写举报原因（300 字以内）', '举报评价', {
      inputType: 'textarea',
      inputPlaceholder: '例如：广告内容、辱骂、与商品无关',
      inputValidator: (input: string) =>
        input && input.trim()
          ? input.trim().length <= 300 || '举报原因最多 300 字'
          : '举报原因不能为空',
      confirmButtonText: '提交举报',
      cancelButtonText: '取消',
    })
    await reportReview(review.id, value.trim())
    ElMessage.success('举报已提交，等待平台处理')
    await loadReviews(reviewPage.value)
  } catch (error) {
    if (error !== 'cancel' && error !== 'close' && error instanceof Error) {
      ElMessage.error(error.message)
    }
  }
}

function requireLogin(): boolean {
  if (!auth.user) {
    ElMessage.warning('请先登录后再购买')
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return false
  }
  if (auth.user.role !== 'CONSUMER') {
    ElMessage.warning('只有消费者可以购买商品')
    return false
  }
  return true
}

async function add(goCheckout: boolean) {
  if (addLoading.value || !requireLogin() || !currentSku.value) return
  if (healthMatch.value.matchedAllergens.length > 0) {
    try {
      await ElMessageBox.confirm(
        `「${product.value?.title}」含有你标注的过敏原（${healthMatch.value.matchedAllergens.join('、')}），确定仍要继续吗？`,
        '过敏原提醒',
        {
          type: 'warning',
          confirmButtonText: '继续下单',
          cancelButtonText: '再看看',
        },
      )
    } catch {
      return
    }
  }
  addLoading.value = true
  try {
    const item = await addCart(currentSku.value.id, quantity.value)
    if (goCheckout) {
      await cart.refresh()
      await router.push({
        name: 'shop-checkout',
        query: {
          ids: String(item.id),
          buyNowSkuId: String(currentSku.value.id),
          buyNowQuantity: String(quantity.value),
        },
      })
    } else {
      await cart.notifyAdded()
      ElMessage.success('已加入购物车')
    }
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加入购物车失败')
  } finally {
    addLoading.value = false
  }
}

async function toggleFavorite() {
  if (!requireLogin() || !product.value) return
  favoriteLoading.value = true
  try {
    if (favorite.value) {
      await removeFavorite(product.value.id)
      favorite.value = false
      ElMessage.success('已取消收藏')
    } else {
      await addFavorite(product.value.id)
      favorite.value = true
      ElMessage.success('已收藏')
    }
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '收藏操作失败')
  } finally {
    favoriteLoading.value = false
  }
}

function selectSku(sku: SkuInfo) {
  if (sku.stock <= 0) return
  selectedSkuId.value = sku.id
  quantity.value = 1
}

function changeQuantity(value: number | undefined) {
  const max = Math.min(99, currentSku.value?.stock ?? 1)
  const next = Number(value ?? 1)
  quantity.value = Math.min(max, Math.max(1, Number.isFinite(next) ? next : 1))
}
</script>

<template>
  <div class="detail-page">
    <button type="button" class="back-link" @click="router.back()">
      <el-icon><ArrowLeft /></el-icon>
      返回
    </button>

    <div v-if="loading" v-loading="loading" class="loading-block"></div>

    <el-empty v-else-if="error || !product" :description="error || '商品不存在'">
      <el-button type="primary" plain @click="router.push(productsPath)">回到商品列表</el-button>
    </el-empty>

    <template v-else>
      <section class="detail-grid">
        <div class="image-panel">
          <SafeImage :src="product.mainImage" :alt="product.title" loading="eager" />
          <span class="category-tag">{{ product.categoryName }}</span>
        </div>

        <div class="info-panel">
          <p class="breadcrumb">首页 / {{ product.categoryName }} / {{ product.title }}</p>
          <h1>{{ product.title }}</h1>
          <p class="subtitle">{{ product.subtitle }}</p>

          <div v-if="healthMatch.matchedGoal || healthMatch.matchedAllergens.length > 0" class="health-notices">
            <span v-if="healthMatch.matchedGoal" class="detail-goal-badge">契合你的健康目标</span>
            <el-alert
              v-if="healthMatch.matchedAllergens.length > 0"
              type="warning"
              :closable="false"
              show-icon
              :title="`含过敏原：${healthMatch.matchedAllergens.join('、')}，请确认后再购买`"
            />
          </div>

          <div v-if="product.reviewCount > 0" class="rating-line">
            <el-rate :model-value="product.averageRating" disabled allow-half />
            <span>{{ product.averageRating.toFixed(1) }} 分 · {{ product.reviewCount }} 条已发布评价</span>
          </div>

          <div class="price-row">
            <span class="price tabular-nums">{{ formatPrice(currentSku?.priceCents ?? product.priceCents) }}</span>
            <span class="stock tabular-nums" :class="{ low: (currentSku?.stock ?? 0) <= 5 }">
              {{ (currentSku?.stock ?? 0) > 0 ? `库存 ${currentSku?.stock} 件` : '当前规格已售罄' }}
            </span>
          </div>

          <div class="option-block">
            <span class="option-label">选择规格</span>
            <div class="sku-list">
              <button
                v-for="sku in product.skus"
                :key="sku.id"
                type="button"
                class="sku-chip"
                :class="{ active: selectedSkuId === sku.id, disabled: sku.stock <= 0 }"
                :disabled="sku.stock <= 0"
                @click="selectSku(sku)"
              >
                <span>{{ sku.name }}</span>
                <small>{{ formatPrice(sku.priceCents) }}</small>
              </button>
            </div>
          </div>

          <div class="option-block quantity-block">
            <span class="option-label">购买数量</span>
            <el-input-number
              :model-value="quantity"
              :min="1"
              :max="Math.min(99, currentSku?.stock ?? 1)"
              :disabled="!currentSku || currentSku.stock <= 0"
              @change="changeQuantity"
            />
            <span class="quantity-hint">单次最多 99 件</span>
          </div>

          <div class="action-row">
            <el-button
              type="primary"
              size="large"
              class="buy-button"
              :loading="addLoading"
              :disabled="!canBuy"
              @click="add(true)"
            >
              立即购买
            </el-button>
            <el-button size="large" class="buy-button" :loading="addLoading" :disabled="!canBuy || addLoading" @click="add(false)">
              <el-icon><ShoppingCart /></el-icon>
              加入购物车
            </el-button>
            <el-button
              text
              size="large"
              :loading="favoriteLoading"
              class="favorite-button"
              @click="toggleFavorite"
            >
              <el-icon v-if="favorite"><StarFilled /></el-icon>
              <el-icon v-else><Star /></el-icon>
              {{ favorite ? '已收藏' : '收藏' }}
            </el-button>
          </div>

          <div class="service-note">
            <span>在线支付</span>
            <span>下单后由商家发货</span>
            <span>已完成订单可评价 · 6 步内完成购买</span>
          </div>
        </div>
      </section>

      <section class="description-card">
        <div>
          <p class="eyebrow">ABOUT THIS DISH</p>
          <h2>商品介绍</h2>
        </div>
        <p>{{ product.description }}</p>
      </section>

      <section class="nutrition-card">
        <div>
          <p class="eyebrow">NUTRITION</p>
          <h2>营养与标签</h2>
        </div>
        <div class="nutrition-grid">
          <div><span>热量</span><strong>{{ product.calories }}<small> kcal</small></strong></div>
          <div><span>蛋白质</span><strong>{{ product.proteinGrams }}<small> g</small></strong></div>
          <div><span>碳水</span><strong>{{ product.carbsGrams }}<small> g</small></strong></div>
          <div><span>脂肪</span><strong>{{ product.fatGrams }}<small> g</small></strong></div>
        </div>
        <div class="nutrition-tags">
          <span v-for="label in goalLabels(product.goalTags)" :key="`goal-${label}`" class="nutrition-tag goal">
            {{ label }}
          </span>
          <span v-for="label in dietLabels(product.dietTags)" :key="`diet-${label}`" class="nutrition-tag diet">
            {{ label }}
          </span>
          <span v-if="splitTags(product.allergens).length" class="allergen-note">
            过敏原：{{ splitTags(product.allergens).join('、') }}
          </span>
        </div>
      </section>

      <section class="review-section">
        <div class="review-heading">
          <div>
            <p class="eyebrow">REVIEWS</p>
            <h2>商品评价</h2>
          </div>
          <div v-if="reviews && reviews.total > 0" class="review-summary">
            <el-rate :model-value="reviews.averageRating" disabled allow-half />
            <strong>{{ reviews.averageRating.toFixed(1) }}</strong>
            <span>共 {{ reviews.total }} 条</span>
          </div>
        </div>

        <div v-loading="reviewsLoading" class="review-body">
          <el-empty
            v-if="!reviewsLoading && (!reviews || reviews.items.length === 0)"
            description="还没有已发布评价"
          >
            <p class="review-empty-hint">完成订单后可以在订单详情中评价；好评与建议都会展示在这里。</p>
          </el-empty>

          <div v-else class="review-list">
            <article v-for="review in reviews?.items ?? []" :key="review.id" class="review-card">
              <header class="review-top">
                <span class="reviewer">{{ review.reviewerNickname }}</span>
                <el-rate :model-value="review.rating" disabled />
                <span class="review-time">{{ formatDateTime(review.createdAt) }}</span>
              </header>
              <p class="review-content">{{ review.content }}</p>
              <ReviewImages v-if="review.images.length" :images="review.images" />
              <div v-if="review.reply" class="reply-box">
                <span class="reply-label">商家回复</span>
                <p>{{ review.reply.content }}</p>
                <time>{{ formatDateTime(review.reply.createdAt) }}</time>
              </div>
              <footer class="review-actions">
                <el-button
                  v-if="review.canReport"
                  text
                  size="small"
                  type="warning"
                  @click="report(review)"
                >
                  举报评价
                </el-button>
                <span v-else-if="review.reportedByMe" class="report-note">
                  已举报 · {{ review.myReportStatusLabel || '待处理' }}
                </span>
              </footer>
            </article>
          </div>

          <div v-if="reviews && reviews.total > REVIEW_PAGE_SIZE" class="review-pagination">
            <el-pagination
              background
              layout="prev, pager, next"
              :page-size="REVIEW_PAGE_SIZE"
              :total="reviews.total"
              :current-page="reviewPage"
              @current-change="loadReviews"
            />
          </div>
        </div>
      </section>
    </template>

    <div v-if="product && !error" class="mobile-buy-bar">
      <div class="mobile-buy-price">
        <strong>{{ formatPrice(currentSku?.priceCents ?? product.priceCents) }}</strong>
        <span>{{ currentSku ? `已选 ${currentSku.name}` : '请选择规格' }}</span>
      </div>
      <el-button size="large" :loading="addLoading" :disabled="!canBuy || addLoading" @click="add(false)">加入购物车</el-button>
      <el-button type="primary" size="large" :loading="addLoading" :disabled="!canBuy || addLoading" @click="add(true)">
        立即购买
      </el-button>
    </div>
  </div>
</template>

<style scoped>
.detail-page {
  display: flex;
  flex-direction: column;
  gap: 22px;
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

.loading-block {
  min-height: 380px;
}

.detail-grid {
  display: grid;
  grid-template-columns: 1fr 0.95fr;
  gap: 34px;
  align-items: start;
}

.image-panel {
  position: relative;
  overflow: hidden;
  aspect-ratio: 4 / 3;
  background: #eae4d7;
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: 22px;
  box-shadow: var(--shadow-sm);
}

.image-panel img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.category-tag {
  position: absolute;
  top: 16px;
  left: 16px;
  padding: 6px 11px;
  font-size: 11px;
  color: var(--brand);
  background: rgba(251, 250, 246, 0.9);
  border-radius: 999px;
  backdrop-filter: blur(6px);
}

.info-panel {
  padding: 8px 0;
}

.breadcrumb {
  margin: 0 0 14px;
  font-size: 11px;
  color: #9a9587;
}

h1 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: clamp(30px, 4vw, 42px);
  line-height: 1.14;
  letter-spacing: -0.02em;
}

.health-notices {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 8px;
  margin-top: 14px;
}

.detail-goal-badge {
  padding: 4px 10px;
  font-size: 12px;
  font-weight: 600;
  color: var(--brand-deep);
  background: #e1f2ea;
  border-radius: var(--radius-pill);
}

.subtitle {
  margin: 12px 0 0;
  font-size: 14px;
  color: var(--muted);
}

.rating-line {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 12px;
  font-size: 11px;
  color: var(--muted);
}

.price-row {
  display: flex;
  align-items: baseline;
  gap: 16px;
  margin-top: 24px;
  padding-bottom: 20px;
  border-bottom: 1px solid var(--line);
}

.price {
  font-size: 34px;
  font-weight: 700;
  letter-spacing: -0.03em;
  color: var(--accent);
}

.stock {
  font-size: 12px;
  color: var(--muted);
}

.stock.low {
  color: #b44935;
}

.option-block {
  margin-top: 22px;
}

.option-label {
  display: block;
  margin-bottom: 10px;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.08em;
  color: var(--muted);
}

.sku-list {
  display: flex;
  flex-wrap: wrap;
  gap: 9px;
}

.sku-chip {
  display: inline-flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 3px;
  padding: 9px 13px;
  font: inherit;
  font-size: 12px;
  color: var(--ink);
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 10px;
  cursor: pointer;
  transition: all 0.18s ease;
}

.sku-chip small {
  font-size: 10px;
  color: var(--muted);
}

.sku-chip:hover,
.sku-chip.active {
  border-color: var(--brand);
  background: #eef6f2;
}

.sku-chip.disabled {
  opacity: 0.42;
  cursor: not-allowed;
}

.quantity-block {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.quantity-block .option-label {
  margin-bottom: 0;
  width: 100%;
}

.quantity-hint {
  font-size: 11px;
  color: #9a9587;
}

.action-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-top: 28px;
}

.favorite-button {
  color: var(--muted);
}

.service-note {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 24px;
  padding-top: 16px;
  font-size: 11px;
  color: #9a9587;
  border-top: 1px solid var(--line);
}

.service-note span::before {
  content: '·';
  margin-right: 6px;
  color: var(--accent);
}

.description-card {
  display: grid;
  grid-template-columns: 220px 1fr;
  gap: 24px;
  padding: 26px;
  background: rgba(255, 255, 255, 0.64);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.eyebrow {
  margin: 0 0 8px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.description-card h2 {
  margin: 0;
  font-size: 20px;
}

.description-card p:last-child {
  margin: 0;
  font-size: 14px;
  line-height: 1.9;
  color: var(--muted);
}

.nutrition-card {
  display: grid;
  grid-template-columns: 220px 1fr;
  gap: 24px;
  padding: 26px;
  background: rgba(255, 255, 255, 0.64);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.nutrition-card h2 {
  margin: 0;
  font-size: 20px;
}

.nutrition-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
  grid-column: 2;
}

.nutrition-grid div {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 10px;
}

.nutrition-grid span {
  font-size: 11px;
  color: var(--muted);
}

.nutrition-grid strong {
  font-size: 20px;
  letter-spacing: -0.02em;
}

.nutrition-grid small {
  font-size: 10px;
  font-weight: 500;
  color: var(--muted);
}

.nutrition-tags {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  grid-column: 2;
}

.nutrition-tag {
  padding: 4px 10px;
  font-size: 11px;
  border-radius: 999px;
}

.nutrition-tag.goal {
  color: #9a5b22;
  background: #f7eadb;
}

.nutrition-tag.diet {
  color: #4f6b3f;
  background: #edf3e5;
}

.allergen-note {
  margin-left: auto;
  font-size: 11px;
  color: #a05b52;
}

@media (max-width: 760px) {
  .nutrition-card {
    grid-template-columns: 1fr;
  }

  .nutrition-grid,
  .nutrition-tags {
    grid-column: 1;
  }

  .nutrition-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

.review-section {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 26px;
  background: rgba(255, 255, 255, 0.64);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.review-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  flex-wrap: wrap;
}

.review-heading h2 {
  margin: 0;
  font-size: 20px;
}

.review-summary {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 11px;
  color: var(--muted);
}

.review-summary strong {
  font-size: 22px;
  color: var(--accent);
}

.review-body {
  min-height: 80px;
}

.review-list {
  display: flex;
  flex-direction: column;
}

.review-card {
  padding: 16px 0;
  border-top: 1px solid var(--line);
}

.review-card:first-child {
  padding-top: 0;
  border-top: 0;
}

.review-top {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.reviewer {
  font-size: 12px;
  font-weight: 600;
}

.review-time {
  margin-left: auto;
  font-size: 10px;
  color: #9a9587;
}

.review-content {
  margin: 10px 0;
  font-size: 13px;
  line-height: 1.8;
  color: var(--ink);
}

.reply-box {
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

.review-actions {
  display: flex;
  justify-content: flex-end;
  min-height: 20px;
  margin-top: 6px;
}

.report-note {
  font-size: 10px;
  color: #9a9587;
}

.review-pagination {
  display: flex;
  justify-content: center;
  margin-top: 16px;
}

.review-empty-hint {
  margin: 0;
  font-size: 11px;
  color: var(--muted);
}

.mobile-buy-bar {
  display: none;
}

@media (max-width: 720px) {
  .detail-page {
    padding-bottom: calc(88px + env(safe-area-inset-bottom));
  }

  .action-row .buy-button {
    display: none;
  }

  .mobile-buy-bar {
    position: fixed;
    right: 0;
    bottom: 0;
    left: 0;
    z-index: 45;
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 10px 14px calc(10px + env(safe-area-inset-bottom));
    background: rgba(251, 250, 246, 0.97);
    border-top: 1px solid var(--line);
    box-shadow: 0 -10px 28px rgba(31, 55, 47, 0.1);
    backdrop-filter: blur(16px);
  }

  .mobile-buy-price {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: 2px;
    min-width: 0;
  }

  .mobile-buy-price strong {
    font-size: 20px;
    color: var(--accent);
    letter-spacing: -0.02em;
  }

  .mobile-buy-price span {
    overflow: hidden;
    font-size: 10px;
    color: var(--muted);
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .mobile-buy-bar :deep(.el-button) {
    margin-left: 0;
    padding: 10px 12px;
    font-size: 12px;
  }

  .detail-grid {
    gap: 18px;
  }
}

@media (max-width: 860px) {
  .detail-grid {
    grid-template-columns: 1fr;
  }

  .description-card {
    grid-template-columns: 1fr;
    gap: 12px;
  }
}

@media (max-width: 560px) {
  .review-time {
    margin-left: 0;
    flex-basis: 100%;
  }
}
</style>
