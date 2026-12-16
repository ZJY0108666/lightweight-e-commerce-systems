<script setup lang="ts">
import { computed, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { Plus } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import QuickAddDialog from './QuickAddDialog.vue'
import SafeImage from './SafeImage.vue'
import { addCart } from '../api/cart'
import { fetchProduct } from '../api/catalog'
import { useAuthStore } from '../stores/auth'
import { useCartStore } from '../stores/cart'
import { useHealthStore } from '../stores/health'
import type { ProductDetail, ProductSummary } from '../types'
import { splitPrice } from '../utils/format'
import { dietLabels, goalLabels } from '../utils/food'
import { matchDishHealth } from '../utils/healthMatch'
import { shopProductPath } from '../utils/shopRoute'

const props = defineProps<{ product: ProductSummary; showShopBadge?: boolean }>()

const auth = useAuthStore()
const cart = useCartStore()
const health = useHealthStore()
const router = useRouter()
const route = useRoute()

const adding = ref(false)
const quickAddVisible = ref(false)
const quickAddProduct = ref<ProductDetail | null>(null)

const priceParts = computed(() => splitPrice(props.product.priceCents))
const healthMatch = computed(() => matchDishHealth(props.product, health.profile))
const cannotQuickAdd = computed(() => props.product.soldOut || !props.product.valid)

async function handleQuickAdd() {
  if (cannotQuickAdd.value || adding.value) return
  if (!auth.user) {
    ElMessage.warning('请先登录后再加购')
    await router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  if (auth.user.role !== 'CONSUMER') {
    ElMessage.warning('只有消费者可以加购')
    return
  }

  adding.value = true
  try {
    const detail = await fetchProduct(props.product.shopId, props.product.id)
    const availableSkus = detail.skus.filter((sku) => sku.stock > 0)
    if (availableSkus.length === 0) {
      ElMessage.warning('该商品暂时售罄')
      return
    }
    if (availableSkus.length === 1) {
      const targetSku = availableSkus[0]
      if (!targetSku) return
      const detailMatch = matchDishHealth(detail, health.profile)
      if (detailMatch.matchedAllergens.length > 0) {
        try {
          await ElMessageBox.confirm(
            `「${detail.title}」含你标注的过敏原（${detailMatch.matchedAllergens.join('、')}），确定仍要加入购物车吗？`,
            '过敏原提醒',
            {
              type: 'warning',
              confirmButtonText: '确认加购',
              cancelButtonText: '再看看',
            },
          )
        } catch {
          return
        }
      }
      await addCart(targetSku.id, 1)
      await cart.notifyAdded()
      ElMessage.success(`已将「${detail.title}」加入购物车`)
      return
    }
    quickAddProduct.value = detail
    quickAddVisible.value = true
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载商品规格失败')
  } finally {
    adding.value = false
  }
}
</script>

<template>
  <div class="product-card-wrap">
    <RouterLink
      :to="shopProductPath(product.shopId, product.id)"
      class="product-card"
      :class="{ soldOut: product.soldOut, invalid: !product.valid }"
    >
      <div class="product-image">
        <SafeImage :src="product.mainImage" :alt="product.title" />
        <span class="category-tag">{{ product.categoryName }}</span>
        <span v-if="showShopBadge" class="shop-tag">{{ product.shopName }}</span>
        <span v-if="product.soldOut" class="image-badge">售罄</span>
        <span v-else-if="!product.valid" class="image-badge invalid-badge">已下架</span>
      </div>
      <div class="product-body">
        <div v-if="healthMatch.matchedAllergens.length > 0 || healthMatch.matchedGoal" class="health-row">
          <span v-if="healthMatch.matchedAllergens.length > 0" class="health-badge allergen">
            含过敏原：{{ healthMatch.matchedAllergens.join('、') }}
          </span>
          <span v-if="healthMatch.matchedGoal" class="health-badge goal">
            契合你的目标
          </span>
        </div>
        <h3>{{ product.title }}</h3>
        <p>{{ product.subtitle }}</p>
        <div class="food-tags">
          <span v-if="product.calories > 0" class="food-tag nutrition">{{ product.calories }} kcal</span>
          <span v-if="product.proteinGrams > 0" class="food-tag nutrition">蛋白 {{ product.proteinGrams }}g</span>
          <span v-for="label in goalLabels(product.goalTags).slice(0, 2)" :key="label" class="food-tag goal">
            {{ label }}
          </span>
          <span v-for="label in dietLabels(product.dietTags).slice(0, 2)" :key="label" class="food-tag diet">
            {{ label }}
          </span>
        </div>
        <div class="product-meta">
          <span class="price tabular-nums">
            <span class="price-symbol">{{ priceParts.symbol }}</span>
            <span class="price-whole">{{ priceParts.whole }}</span>
            <span class="price-decimal">{{ priceParts.decimal }}</span>
            <small> 起</small>
          </span>
          <div class="meta-right">
            <span class="stock tabular-nums">{{ product.totalStock > 0 ? `库存 ${product.totalStock}` : '已售罄' }}</span>
            <button
              type="button"
              class="quick-add-btn"
              :disabled="cannotQuickAdd || adding"
              :title="cannotQuickAdd ? '暂不可购买' : '快捷加购'"
              aria-label="快捷加购"
              @click.prevent.stop="handleQuickAdd"
            >
              <el-icon><Plus /></el-icon>
            </button>
          </div>
        </div>
      </div>
    </RouterLink>

    <QuickAddDialog v-model="quickAddVisible" :product="quickAddProduct" />
  </div>
</template>

<style scoped>
.product-card-wrap {
  display: flex;
}

.product-card {
  width: 100%;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-xs);
  transition:
    transform 0.26s var(--ease-out),
    box-shadow 0.26s var(--ease-out),
    border-color 0.26s var(--ease-out);
}

.product-card:hover {
  transform: translateY(-3px);
  border-color: rgba(31, 111, 92, 0.24);
  box-shadow: var(--shadow-hover);
}

.product-card.invalid {
  opacity: 0.62;
}

.product-image {
  position: relative;
  aspect-ratio: 4 / 3;
  overflow: hidden;
  background: #eae4d7;
}

.product-image :deep(img) {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.45s var(--ease-out);
}

.product-card:hover .product-image :deep(img) {
  transform: scale(1.04);
}

.category-tag {
  position: absolute;
  top: 12px;
  left: 12px;
  padding: 4px 10px;
  font-size: 11px;
  font-weight: 500;
  letter-spacing: 0.04em;
  color: var(--brand-deep);
  background: rgba(255, 255, 255, 0.9);
  border-radius: var(--radius-pill);
  backdrop-filter: blur(8px);
}

.shop-tag {
  position: absolute;
  bottom: 10px;
  left: 12px;
  padding: 3px 9px;
  font-size: 11px;
  font-weight: 500;
  color: #f6f1e6;
  background: rgba(21, 56, 47, 0.78);
  border-radius: var(--radius-pill);
  backdrop-filter: blur(6px);
}

.health-row {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}

.health-badge {
  padding: 2px 8px;
  font-size: 11px;
  font-weight: 600;
  line-height: 1.4;
  border-radius: var(--radius-pill);
}

.health-badge.goal {
  color: var(--brand-deep);
  background: #e1f2ea;
}

.health-badge.allergen {
  color: #b44935;
  background: #fdeceb;
}

.image-badge {
  position: absolute;
  top: 12px;
  right: 12px;
  padding: 4px 10px;
  font-size: 11px;
  font-weight: 600;
  color: #fffaf0;
  background: rgba(28, 42, 39, 0.72);
  border-radius: 999px;
}

.image-badge.invalid-badge {
  background: rgba(120, 113, 99, 0.8);
}

.product-body {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 8px;
  padding: 16px 18px 18px;
}

h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 650;
  line-height: 1.35;
  letter-spacing: -0.01em;
  color: var(--ink);
}

p {
  display: -webkit-box;
  min-height: 36px;
  margin: 0;
  overflow: hidden;
  font-size: 12px;
  line-height: 1.5;
  color: var(--muted);
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.food-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  min-height: 24px;
}

.food-tag {
  padding: 3px 8px;
  font-size: 11px;
  font-weight: 500;
  line-height: 1.35;
  color: var(--muted);
  background: #f2efe7;
  border-radius: var(--radius-pill);
}

.food-tag.nutrition {
  color: var(--brand-deep);
  background: #e8f3ee;
}

.food-tag.goal {
  color: #b45b25;
  background: #fdf1e7;
}

.food-tag.diet {
  color: #3f6236;
  background: #edf4e7;
}

.product-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: auto;
  padding-top: 6px;
}

.meta-right {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.quick-add-btn {
  display: inline-grid;
  place-items: center;
  width: 30px;
  height: 30px;
  padding: 0;
  color: #fffaf0;
  background: var(--brand);
  border: 0;
  border-radius: 50%;
  box-shadow: 0 4px 10px rgba(31, 111, 92, 0.22);
  cursor: pointer;
  transition:
    transform 0.2s var(--ease-out),
    background 0.2s var(--ease-out),
    box-shadow 0.2s var(--ease-out);
}

.quick-add-btn:hover:not(:disabled) {
  background: var(--brand-deep);
  transform: scale(1.08);
  box-shadow: 0 6px 14px rgba(21, 77, 64, 0.28);
}

.quick-add-btn:disabled {
  background: #c8cfc9;
  box-shadow: none;
  cursor: not-allowed;
}

.price {
  display: inline-flex;
  align-items: baseline;
  color: var(--accent);
  letter-spacing: -0.02em;
}

.price-symbol {
  font-size: 13px;
  font-weight: 600;
  margin-right: 1px;
}

.price-whole {
  font-size: 20px;
  font-weight: 700;
  line-height: 1;
}

.price-decimal {
  font-size: 13px;
  font-weight: 500;
}

.price small {
  margin-left: 3px;
  font-size: 11px;
  font-weight: 500;
  color: var(--muted);
}

.stock {
  font-size: 12px;
  color: var(--muted);
}

@media (max-width: 480px) {
  .product-body {
    gap: 6px;
    padding: 11px 12px 13px;
  }

  h3 {
    font-size: 14px;
  }

  p {
    min-height: 0;
    font-size: 12px;
  }

  .food-tags {
    max-height: 24px;
    overflow: hidden;
  }

  .food-tag {
    font-size: 11px;
    padding: 2px 7px;
  }

  .price-whole {
    font-size: 18px;
  }

  .stock {
    display: none;
  }

  .category-tag {
    top: 8px;
    left: 8px;
    padding: 3px 8px;
    font-size: 11px;
  }
}
</style>
