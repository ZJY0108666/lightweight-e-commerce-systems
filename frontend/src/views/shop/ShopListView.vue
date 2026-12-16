<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { ArrowRight, Shop } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { fetchShops } from '../../api/catalog'
import type { ShopInfo } from '../../types'
import { shopPath } from '../../utils/shopRoute'

const shops = ref<ShopInfo[]>([])
const loading = ref(false)

onMounted(load)

async function load() {
  loading.value = true
  try {
    shops.value = await fetchShops()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '店铺加载失败')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="shop-list-page">
    <header class="page-heading">
      <div>
        <p class="eyebrow">MARKETPLACE</p>
        <h1>逛一逛今天的店铺</h1>
        <p class="heading-sub">每家店独立经营，选一家开始点餐。</p>
      </div>
    </header>

    <div v-if="loading && shops.length === 0" class="shop-grid">
      <div v-for="n in 3" :key="n" class="shop-skeleton-card">
        <el-skeleton animated>
          <template #template>
            <div style="display: flex; gap: 14px; align-items: flex-start">
              <el-skeleton-item variant="rect" style="width: 48px; height: 48px; border-radius: 14px" />
              <div style="flex: 1">
                <el-skeleton-item variant="h3" style="width: 55%" />
                <el-skeleton-item variant="text" style="margin-top: 12px" />
                <el-skeleton-item variant="text" style="width: 70%; margin-top: 6px" />
              </div>
            </div>
          </template>
        </el-skeleton>
      </div>
    </div>

    <div v-else-if="!loading && shops.length === 0" class="empty-panel">
      <el-empty description="暂时没有营业中的店铺">
        <el-button type="primary" plain @click="load">重新加载</el-button>
      </el-empty>
    </div>

    <div v-else class="shop-grid">
      <RouterLink
        v-for="shop in shops"
        :key="shop.id"
        :to="shopPath(shop.id)"
        class="shop-card"
      >
        <div class="shop-mark">
          <el-icon :size="24"><Shop /></el-icon>
        </div>
        <div class="shop-body">
          <div class="shop-title">
            <h2>{{ shop.name }}</h2>
            <span class="shop-status">营业中</span>
          </div>
          <p>{{ shop.intro || '欢迎进店看看今日供应。' }}</p>
          <span class="shop-contact">{{ shop.contact || '到店自提' }}</span>
        </div>
        <el-icon class="shop-arrow"><ArrowRight /></el-icon>
      </RouterLink>
    </div>
  </div>
</template>

<style scoped>
.shop-list-page {
  display: flex;
  flex-direction: column;
  gap: 26px;
}

.page-heading {
  padding: 28px 30px;
  color: #f6f1e6;
  background:
    radial-gradient(circle at 88% 12%, rgba(232, 178, 122, 0.3), transparent 34%),
    linear-gradient(145deg, #133f35, #1b5748 58%, #164537);
  border-radius: 22px;
}

.eyebrow {
  margin: 0 0 10px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: #e8b27a;
}

.page-heading h1 {
  margin: 0;
  font-size: clamp(28px, 4vw, 44px);
  letter-spacing: -0.03em;
}

.heading-sub {
  margin: 12px 0 0;
  font-size: 13px;
  color: rgba(246, 241, 230, 0.72);
}

.shop-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 18px;
}

.shop-skeleton-card,
.empty-panel {
  padding: 22px;
  background: rgba(255, 255, 255, 0.76);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.shop-card {
  display: grid;
  grid-template-columns: 48px minmax(0, 1fr) 24px;
  gap: 16px;
  align-items: start;
  padding: 22px;
  color: var(--ink);
  text-decoration: none;
  background: rgba(255, 255, 255, 0.76);
  border: 1px solid var(--line);
  border-radius: 18px;
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}

.shop-card:hover {
  transform: translateY(-3px);
  border-color: #c9d8d2;
  box-shadow: 0 16px 34px rgba(31, 55, 47, 0.1);
}

.shop-mark {
  display: grid;
  width: 48px;
  height: 48px;
  place-items: center;
  color: #f6f1e6;
  background: var(--brand);
  border-radius: 14px;
}

.shop-body {
  min-width: 0;
}

.shop-title {
  display: flex;
  align-items: center;
  gap: 10px;
}

.shop-title h2 {
  margin: 0;
  font-size: 19px;
  letter-spacing: -0.02em;
}

.shop-status {
  padding: 3px 8px;
  font-size: 10px;
  color: #2d6a4f;
  background: #e7f3ec;
  border-radius: 999px;
}

.shop-body p {
  margin: 10px 0 12px;
  font-size: 13px;
  line-height: 1.65;
  color: var(--muted);
}

.shop-contact {
  font-size: 12px;
  color: var(--muted);
}

.shop-arrow {
  margin-top: 12px;
  color: var(--muted);
}

@media (max-width: 640px) {
  .page-heading {
    padding: 24px 22px;
  }

  .shop-grid {
    grid-template-columns: 1fr;
  }
}
</style>
