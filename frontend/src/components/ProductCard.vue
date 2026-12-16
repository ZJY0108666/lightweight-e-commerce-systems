<script setup lang="ts">
import { RouterLink } from 'vue-router'
import SafeImage from './SafeImage.vue'
import type { ProductSummary } from '../types'
import { formatPrice } from '../utils/format'
import { dietLabels, goalLabels } from '../utils/food'
import { shopProductPath } from '../utils/shopRoute'

defineProps<{ product: ProductSummary }>()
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
        <span class="price">{{ formatPrice(product.priceCents) }}<small> 起</small></span>
        <span class="stock">{{ product.totalStock > 0 ? `库存 ${product.totalStock}` : '已售罄' }}</span>
      </div>
    </div>
  </RouterLink>
</template>

<style scoped>
.product-card {
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: rgba(255, 255, 255, 0.74);
  border: 1px solid var(--line);
  border-radius: 16px;
  transition: transform 0.22s ease, box-shadow 0.22s ease, border-color 0.22s ease;
}

.product-card:hover {
  transform: translateY(-4px);
  border-color: #c9d8d2;
  box-shadow: 0 18px 36px rgba(31, 55, 47, 0.1);
}

.product-card.invalid {
  opacity: 0.62;
}

.product-image {
  position: relative;
  aspect-ratio: 4 / 3;
  overflow: hidden;
  background: #e8e1d3;
}

.product-image img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.4s ease;
}

.product-card:hover .product-image img {
  transform: scale(1.035);
}

.category-tag {
  position: absolute;
  top: 12px;
  left: 12px;
  padding: 4px 9px;
  font-size: 10px;
  letter-spacing: 0.06em;
  color: var(--brand);
  background: rgba(251, 250, 246, 0.9);
  border-radius: 999px;
  backdrop-filter: blur(6px);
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
  flex-direction: column;
  gap: 7px;
  padding: 16px 17px 18px;
}

h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 650;
  letter-spacing: -0.01em;
  color: var(--ink);
}

p {
  min-height: 20px;
  margin: 0;
  font-size: 12px;
  line-height: 1.5;
  color: var(--muted);
}

.food-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  min-height: 18px;
}

.food-tag {
  padding: 2px 6px;
  font-size: 9px;
  line-height: 1.4;
  color: var(--muted);
  background: #f2efe7;
  border-radius: 999px;
}

.food-tag.nutrition {
  color: var(--brand);
  background: #e8f1ee;
}

.food-tag.goal {
  color: #9a5b22;
  background: #f7eadb;
}

.food-tag.diet {
  color: #4f6b3f;
  background: #edf3e5;
}

.product-meta {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  margin-top: 4px;
}

.price {
  font-size: 18px;
  font-weight: 700;
  color: var(--accent);
  letter-spacing: -0.02em;
}

.price small {
  font-size: 10px;
  font-weight: 500;
  color: var(--muted);
}

.stock {
  font-size: 10px;
  color: #9a9587;
}

@media (max-width: 480px) {
  .product-body {
    gap: 5px;
    padding: 10px 11px 12px;
  }

  h3 {
    font-size: 13px;
  }

  p {
    display: -webkit-box;
    min-height: 0;
    overflow: hidden;
    font-size: 11px;
    -webkit-box-orient: vertical;
    -webkit-line-clamp: 2;
  }

  .food-tags {
    max-height: 18px;
    overflow: hidden;
  }

  .food-tag {
    font-size: 8px;
  }

  .price {
    font-size: 16px;
  }

  .stock {
    display: none;
  }

  .category-tag {
    top: 8px;
    left: 8px;
    padding: 3px 7px;
    font-size: 9px;
  }
}
</style>
