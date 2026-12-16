<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import {
  ArrowDown,
  Bell,
  Box,
  Calendar,
  ChatDotRound,
  DataLine,
  Dish,
  Goods,
  KnifeFork,
  MagicStick,
  RefreshLeft,
  Shop,
  Stamp,
  Tickets,
  User,
} from '@element-plus/icons-vue'
import ChangePasswordDialog from '../components/ChangePasswordDialog.vue'
import { fetchMerchantOverview, fetchMerchantShop } from '../api/merchantCatalog'
import { fetchUnreadCount } from '../api/message'
import { useAuthStore } from '../stores/auth'
import type { MerchantShop } from '../types'
import { shopPath } from '../utils/shopRoute'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()
const passwordVisible = ref(false)
const unread = ref(0)
const pendingOrderCount = ref(0)
const shop = ref<MerchantShop | null>(null)
let pollTimer: number | undefined

const pageTitleMap: Record<string, string> = {
  'merchant-overview': '经营概览',
  'merchant-menu': '今日菜单',
  'merchant-prep': '备餐工作台',
  'merchant-subscriptions': '午餐订阅',
  'merchant-pickups': '自提核销',
  'merchant-ai': 'AI 店长助手',
  'merchant-customers': '顾客管理',
  'merchant-orders': '订单处理',
  'merchant-after-sales': '售后处理',
  'merchant-products': '商品管理',
  'merchant-product-new': '新增商品',
  'merchant-product-edit': '编辑商品',
  'merchant-inventory': '库存管理',
  'merchant-reviews': '评价管理',
  'merchant-shop': '店铺设置',
  'merchant-messages': '站内消息',
}

const currentSectionTitle = computed(() => {
  const key = typeof route.name === 'string' ? route.name : ''
  return pageTitleMap[key] ?? '工作台'
})

async function loadShop() {
  try {
    shop.value = await fetchMerchantShop()
  } catch {
    shop.value = null
  }
}

async function refreshUnread() {
  try {
    unread.value = await fetchUnreadCount()
  } catch {
    unread.value = 0
  }
}

async function refreshPendingOrders() {
  if (!auth.user || auth.user.role !== 'MERCHANT') {
    pendingOrderCount.value = 0
    return
  }
  try {
    const overview = await fetchMerchantOverview()
    pendingOrderCount.value = overview.pendingShipmentOrders
  } catch {
    // 轮询失败时保留当前徽标，不打扰用户操作
  }
}

onMounted(() => {
  refreshUnread()
  refreshPendingOrders()
  loadShop()
  window.addEventListener('merchant:orders-changed', refreshPendingOrders)
  pollTimer = window.setInterval(() => {
    if (document.visibilityState === 'visible') {
      refreshPendingOrders()
    }
  }, 60_000)
})

onUnmounted(() => {
  window.removeEventListener('merchant:orders-changed', refreshPendingOrders)
  if (pollTimer !== undefined) {
    window.clearInterval(pollTimer)
  }
})

watch(() => route.fullPath, () => {
  refreshUnread()
  loadShop()
})

async function handleCommand(command: string) {
  if (command === 'password') {
    passwordVisible.value = true
    return
  }
  if (command === 'logout') {
    await auth.logout()
    await router.replace('/login')
  }
}
</script>

<template>
  <div class="merchant-shell">
    <aside class="merchant-sidebar">
      <div class="sidebar-brand">
        <span class="brand-badge"><el-icon :size="18"><Shop /></el-icon></span>
        <div class="brand-meta">
          <strong>{{ shop?.name ?? '商家后台' }}</strong>
          <span>商家工作台</span>
        </div>
      </div>

      <nav class="main-nav" aria-label="商家导航">
        <RouterLink to="/merchant/overview">
          <el-icon><DataLine /></el-icon>
          概览
        </RouterLink>
        <RouterLink v-if="shop" :to="shopPath(shop.id)">
          <el-icon><Shop /></el-icon>
          查看店铺
        </RouterLink>
        <RouterLink to="/merchant/menu">
          <el-icon><Dish /></el-icon>
          菜单
        </RouterLink>
        <RouterLink to="/merchant/prep">
          <el-icon><KnifeFork /></el-icon>
          备餐
        </RouterLink>
        <RouterLink to="/merchant/subscriptions">
          <el-icon><Calendar /></el-icon>
          订阅
        </RouterLink>
        <RouterLink to="/merchant/pickups">
          <el-icon><Stamp /></el-icon>
          取餐
        </RouterLink>
        <RouterLink to="/merchant/ai">
          <el-icon><MagicStick /></el-icon>
          AI 店长
        </RouterLink>
        <RouterLink to="/merchant/customers">
          <el-icon><User /></el-icon>
          顾客
        </RouterLink>
        <RouterLink to="/merchant/orders">
          <el-icon><Tickets /></el-icon>
          订单
          <span v-if="pendingOrderCount > 0" class="nav-badge soft tabular-nums">
            {{ pendingOrderCount > 99 ? '99+' : pendingOrderCount }}
          </span>
        </RouterLink>
        <RouterLink to="/merchant/after-sales">
          <el-icon><RefreshLeft /></el-icon>
          售后
        </RouterLink>
        <RouterLink to="/merchant/products">
          <el-icon><Goods /></el-icon>
          商品
        </RouterLink>
        <RouterLink to="/merchant/inventory">
          <el-icon><Box /></el-icon>
          库存
        </RouterLink>
        <RouterLink to="/merchant/reviews">
          <el-icon><ChatDotRound /></el-icon>
          评价
        </RouterLink>
        <RouterLink to="/merchant/shop">
          <el-icon><Shop /></el-icon>
          店铺
        </RouterLink>
        <RouterLink to="/merchant/messages">
          <el-icon><Bell /></el-icon>
          消息
          <span v-if="unread > 0" class="nav-badge tabular-nums">{{ unread > 99 ? '99+' : unread }}</span>
        </RouterLink>
      </nav>
    </aside>

    <div class="console-body">
      <header class="merchant-header">
        <div class="header-inner">
          <div class="breadcrumb">
            <span class="crumb-root">{{ shop?.name ?? '商家工作台' }}</span>
            <span class="crumb-sep">/</span>
            <strong class="crumb-current">{{ currentSectionTitle }}</strong>
          </div>

          <el-dropdown trigger="click" @command="handleCommand">
            <span class="user-trigger">
              <span class="user-avatar"><el-icon><User /></el-icon></span>
              {{ auth.user?.nickname }}
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="password">修改密码</el-dropdown-item>
                <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="merchant-main">
        <RouterView />
      </main>

      <footer class="merchant-footer">轻食商城 · 商家端 · 仅本店数据</footer>
    </div>

    <ChangePasswordDialog v-model="passwordVisible" />
  </div>
</template>

<style scoped>
.merchant-shell {
  min-height: 100vh;
  display: flex;
  background: var(--surface-admin);
}

.merchant-sidebar {
  position: sticky;
  top: 0;
  flex: 0 0 228px;
  height: 100vh;
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding: 20px 14px;
  overflow-y: auto;
  color: rgba(246, 243, 234, 0.86);
  background: linear-gradient(180deg, #132d26 0%, #0f241f 100%);
  border-right: 1px solid rgba(255, 255, 255, 0.06);
}

.sidebar-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 6px 8px 14px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
}

.brand-badge {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  flex: 0 0 auto;
  color: #132d26;
  background: #6ee7b7;
  border-radius: 10px;
}

.brand-meta {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.brand-meta strong {
  overflow: hidden;
  font-family: var(--font-serif);
  font-size: 16px;
  color: #f6f3ea;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.brand-meta span {
  font-size: 11px;
  color: rgba(246, 243, 234, 0.56);
}

.main-nav {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.main-nav a {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding: 9px 12px;
  font-size: 13px;
  color: rgba(246, 243, 234, 0.72);
  border-radius: 10px;
  transition:
    color 0.2s var(--ease-out),
    background 0.2s var(--ease-out);
}

.main-nav a:hover {
  color: #ffffff;
  background: rgba(255, 255, 255, 0.06);
}

.main-nav a.router-link-active {
  color: #ffffff;
  font-weight: 600;
  background: rgba(110, 231, 183, 0.14);
}

.main-nav a.router-link-active::before {
  content: '';
  position: absolute;
  top: 7px;
  bottom: 7px;
  left: 0;
  width: 3px;
  background: #6ee7b7;
  border-radius: 0 3px 3px 0;
}

.nav-badge {
  margin-left: auto;
  min-width: 18px;
  padding: 1px 6px;
  font-size: 11px;
  line-height: 1.35;
  text-align: center;
  color: #fff;
  background: #c97a43;
  border-radius: var(--radius-pill);
}

.nav-badge.soft {
  color: #132d26;
  background: #6ee7b7;
  font-weight: 600;
}

.console-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.merchant-header {
  position: sticky;
  top: 0;
  z-index: 20;
  background: rgba(255, 255, 255, 0.92);
  border-bottom: 1px solid #e4eae6;
  backdrop-filter: blur(12px);
}

.header-inner {
  width: min(1240px, calc(100% - 48px));
  margin: 0 auto;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 13px 0;
}

.breadcrumb {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
}

.crumb-root {
  color: var(--muted);
}

.crumb-sep {
  color: #b8c4be;
}

.crumb-current {
  font-weight: 600;
  color: var(--ink);
}

.user-trigger {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 5px 10px 5px 6px;
  font-size: 13px;
  color: var(--ink);
  background: var(--surface-admin);
  border: 1px solid #e4eae6;
  border-radius: var(--radius-pill);
  cursor: pointer;
  outline: none;
}

.user-avatar {
  display: grid;
  place-items: center;
  width: 24px;
  height: 24px;
  color: var(--brand-deep);
  background: #dfeae4;
  border-radius: 50%;
}

.merchant-main {
  width: min(1240px, calc(100% - 48px));
  margin: 0 auto;
  flex: 1;
  padding: 28px 0 56px;
}

.merchant-footer {
  width: min(1240px, calc(100% - 48px));
  margin: 0 auto;
  padding: 20px 0 26px;
  font-size: 12px;
  color: var(--muted);
  border-top: 1px solid #e2e8e4;
}

@media (max-width: 960px) {
  .merchant-shell {
    flex-direction: column;
  }

  .merchant-sidebar {
    position: static;
    flex: none;
    height: auto;
    gap: 10px;
    padding: 12px 16px;
  }

  .sidebar-brand {
    padding: 0 0 8px;
  }

  .main-nav {
    flex-direction: row;
    overflow-x: auto;
    padding-bottom: 4px;
    scrollbar-width: none;
  }

  .main-nav::-webkit-scrollbar {
    display: none;
  }

  .main-nav a {
    flex: 0 0 auto;
  }

  .main-nav a.router-link-active::before {
    top: auto;
    right: 10px;
    bottom: 0;
    left: 10px;
    width: auto;
    height: 2px;
    border-radius: 2px;
  }
}

@media (max-width: 600px) {
  .header-inner,
  .merchant-main,
  .merchant-footer {
    width: calc(100% - 28px);
  }
}

@media print {
  .merchant-sidebar,
  .merchant-header,
  .merchant-footer {
    display: none !important;
  }

  .merchant-shell {
    display: block;
    background: #fff !important;
  }

  .merchant-main {
    width: 100% !important;
    max-width: none !important;
    padding: 0 !important;
  }
}
</style>
