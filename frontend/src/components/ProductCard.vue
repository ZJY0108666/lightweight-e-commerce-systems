<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import SafeImage from './SafeImage.vue'
import type { ProductSummary } from '../types'
import { splitPrice } from '../utils/format'
import { dietLabels, goalLabels } from '../utils/food'
import { shopProductPath } from '../utils/shopRoute'

const props = defineProps<{ product: ProductSummary }>()
const priceParts = computed(() => splitPrice(props.product.priceCents))
</script>

<template>
  <RouterLink
    :to="shopProductPath(product.shopId, product.id)"
    class="product-card"
    :class="{ soldOut: product.soldOut, invalid: !product.valid }"
  >
    <div class="product-image">
      <SafeImage :src="product.mainImage" :alt="product.title" />
      <span class="category-tag">{{ product.categoryName }}</span>
      <span v-if="product.soldOut" class="image-badge">售罄</span>
      <span v-else-if="!product.valid" class="image-badge invalid-badge">已下架</span>
    </div>
    <div class="product-body">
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
        <span class="stock tabular-nums">{{ product.totalStock > 0 ? `库存 ${product.totalStock}` : '已售罄' }}</span>
      </div>
    </div>
  </RouterLink>
</template>

<style scoped>
.product-card {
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
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  margin-top: auto;
  padding-top: 6px;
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
