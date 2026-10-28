<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, ShoppingCart, Star, StarFilled } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { fetchProduct } from '../../api/catalog'
import { addCart } from '../../api/cart'
import { addFavorite, fetchFavorites, removeFavorite } from '../../api/favorite'
import { useAuthStore } from '../../stores/auth'
import { useCartStore } from '../../stores/cart'
import type { ProductDetail, SkuInfo } from '../../types'
import { formatPrice } from '../../utils/format'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const cart = useCartStore()

const product = ref<ProductDetail | null>(null)
const loading = ref(true)
const error = ref('')
const selectedSkuId = ref<number | null>(null)
const quantity = ref(1)
const favorite = ref(false)
const addLoading = ref(false)
const favoriteLoading = ref(false)

const currentSku = computed<SkuInfo | undefined>(() =>
  product.value?.skus.find((sku) => sku.id === selectedSkuId.value),
)

const canBuy = computed(
  () => !!currentSku.value && currentSku.value.stock >= quantity.value && quantity.value > 0,
)

onMounted(load)

async function load() {
  loading.value = true
  error.value = ''
  try {
    product.value = await fetchProduct(route.params.id as string)
    const firstSku = product.value.skus.find((sku) => sku.stock > 0) ?? product.value.skus[0]
    selectedSkuId.value = firstSku?.id ?? null
    quantity.value = 1
    if (auth.user) {
      const favorites = await fetchFavorites()
      favorite.value = favorites.some((item) => item.id === product.value?.id)
    }
  } catch (e) {
    error.value = e instanceof Error ? e.message : '商品加载失败'
  } finally {
    loading.value = false
  }
}

function requireLogin(): boolean {
  if (!auth.user) {
    ElMessage.warning('请先登录后再购买')
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return false
  }
  return true
}

async function add(goCheckout: boolean) {
  if (!requireLogin() || !currentSku.value) return
  addLoading.value = true
  try {
    const item = await addCart(currentSku.value.id, quantity.value)
    await cart.refresh()
    if (goCheckout) {
      await router.push({ name: 'shop-checkout', query: { ids: String(item.id) } })
    } else {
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
      <el-button type="primary" plain @click="router.push('/shop/products')">回到商品列表</el-button>
    </el-empty>

    <template v-else>
      <section class="detail-grid">
        <div class="image-panel">
          <img :src="product.mainImage" :alt="product.title" />
          <span class="category-tag">{{ product.categoryName }}</span>
        </div>

        <div class="info-panel">
          <p class="breadcrumb">首页 / {{ product.categoryName }} / {{ product.title }}</p>
          <h1>{{ product.title }}</h1>
          <p class="subtitle">{{ product.subtitle }}</p>

          <div class="price-row">
            <span class="price">{{ formatPrice(currentSku?.priceCents ?? product.priceCents) }}</span>
            <span class="stock" :class="{ low: (currentSku?.stock ?? 0) <= 5 }">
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
              :loading="addLoading"
              :disabled="!canBuy"
              @click="add(true)"
            >
              立即购买
            </el-button>
            <el-button size="large" :disabled="!canBuy" @click="add(false)">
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
            <span>模拟支付 · 不接真实资金</span>
            <span>下单后由商家发货</span>
            <span>售后在后续批次接入</span>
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

      <section class="review-placeholder">
        <div>
          <p class="eyebrow">REVIEWS</p>
          <h2>商品评价</h2>
        </div>
        <p>评价、商家回复与举报将在后续批次接入；当前批次先完成购买闭环。</p>
      </section>
    </template>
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
  background: #e8e1d3;
  border: 1px solid var(--line);
  border-radius: 22px;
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
  font-size: clamp(30px, 4vw, 44px);
  line-height: 1.12;
  letter-spacing: -0.035em;
}

.subtitle {
  margin: 12px 0 0;
  font-size: 14px;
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

.description-card,
.review-placeholder {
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

.description-card h2,
.review-placeholder h2 {
  margin: 0;
  font-size: 20px;
}

.description-card p:last-child,
.review-placeholder p:last-child {
  margin: 0;
  font-size: 14px;
  line-height: 1.9;
  color: var(--muted);
}

@media (max-width: 860px) {
  .detail-grid {
    grid-template-columns: 1fr;
  }

  .description-card,
  .review-placeholder {
    grid-template-columns: 1fr;
    gap: 12px;
  }
}
</style>
