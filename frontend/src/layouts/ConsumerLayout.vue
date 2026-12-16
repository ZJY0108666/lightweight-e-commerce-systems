<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch, type Component } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import {
  ArrowDown,
  Dish,
  Download,
  House,
  Search,
  ShoppingCart,
  Tickets,
  User,
} from '@element-plus/icons-vue'
import { fetchShop } from '../api/catalog'
import { fetchUnreadCount } from '../api/message'
import MiniCartDrawer from '../components/MiniCartDrawer.vue'
import { useAuthStore } from '../stores/auth'
import { useCartStore } from '../stores/cart'
import { useHealthStore } from '../stores/health'
import type { ShopInfo } from '../types'
import { shopMenuPath, shopPath, shopPlanPath, shopProductsPath } from '../utils/shopRoute'

interface BeforeInstallPromptEvent extends Event {
  prompt: () => Promise<void>
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>
}

const auth = useAuthStore()
const cart = useCartStore()
const health = useHealthStore()
const route = useRoute()
const router = useRouter()
const isConsumer = computed(() => auth.user?.role === 'CONSUMER')

const keyword = ref('')
const unread = ref(0)
const scrolled = ref(false)
const cartBumping = ref(false)
const installEvent = ref<BeforeInstallPromptEvent | null>(null)
const canInstall = computed(() => !!installEvent.value)
const currentShop = ref<ShopInfo | null>(null)
const UNREAD_THROTTLE_MS = 45_000
let lastUnreadFetchAt = 0
let bumpTimer: number | undefined

const shopId = computed(() => {
  const raw = route.params.shopId
  return typeof raw === 'string' && raw ? raw : null
})
const homePath = computed(() => (shopId.value ? shopPath(shopId.value) : '/shops'))
const menuPath = computed(() => (shopId.value ? shopMenuPath(shopId.value) : '/shops'))
const productsPath = computed(() => (shopId.value ? shopProductsPath(shopId.value) : '/shops'))
const planPath = computed(() => (shopId.value ? shopPlanPath(shopId.value) : '/shops'))
const brandName = computed(() => currentShop.value?.name ?? (shopId.value ? '店铺' : '轻食商城'))

interface TabItem {
  path: string
  label: string
  icon: Component
  match: (path: string) => boolean
}

const tabs = computed<TabItem[]>(() => {
  if (!isConsumer.value) {
    const path = auth.user ? auth.homePath : '/shops'
    return [{ path, label: auth.user ? '后台' : '店铺', icon: User, match: (current) => current === path }]
  }
  return [
    {
      path: homePath.value,
      label: '首页',
      icon: House,
      match: (path: string) => shopId.value !== null && path === homePath.value,
    },
    {
      path: menuPath.value,
      label: '菜单',
      icon: Dish,
      match: (path: string) => shopId.value !== null && path.startsWith(shopMenuPath(shopId.value)),
    },
    { path: '/shop/cart', label: '购物车', icon: ShoppingCart, match: (path: string) => path.startsWith('/shop/cart') },
    { path: '/shop/orders', label: '订单', icon: Tickets, match: (path: string) => path.startsWith('/shop/orders') },
    { path: '/shop/profile', label: '我的', icon: User, match: (path: string) => path.startsWith('/shop/profile') },
  ]
})

async function loadCurrentShop() {
  if (!shopId.value) {
    currentShop.value = null
    return
  }
  try {
    currentShop.value = await fetchShop(shopId.value)
  } catch {
    currentShop.value = null
  }
}

const showTabbar = computed(() => !route.meta.hideTabbar)

function isTabActive(tab: TabItem): boolean {
  return tab.match(route.path)
}

function onBeforeInstall(event: Event) {
  event.preventDefault()
  installEvent.value = event as BeforeInstallPromptEvent
}

async function installApp() {
  if (!installEvent.value) return
  await installEvent.value.prompt()
  await installEvent.value.userChoice
  installEvent.value = null
}

async function refreshUnread(force = false) {
  if (!auth.user || !isConsumer.value) {
    unread.value = 0
    lastUnreadFetchAt = 0
    return
  }
  const now = Date.now()
  if (!force && now - lastUnreadFetchAt < UNREAD_THROTTLE_MS) {
    return
  }
  lastUnreadFetchAt = now
  try {
    unread.value = await fetchUnreadCount()
  } catch {
    unread.value = 0
  }
}

function onScroll() {
  scrolled.value = window.scrollY > 16
}

function submitSearch() {
  const q = keyword.value.trim()
  if (shopId.value) {
    router.push({
      name: 'shop-products',
      params: { shopId: shopId.value },
      query: q ? { keyword: q } : {},
    })
    return
  }
  router.push({
    name: 'shop-list',
    query: q ? { keyword: q } : {},
  })
}

function goLogin() {
  router.push({ name: 'login', query: { redirect: route.fullPath } })
}

async function handleCommand(command: string) {
  if (command === 'profile') {
    await router.push({ name: 'shop-profile' })
  } else if (command === 'orders') {
    await router.push({ name: 'shop-orders' })
  } else if (command === 'after-sales') {
    await router.push({ name: 'shop-after-sales' })
  } else if (command === 'reviews') {
    await router.push({ name: 'shop-profile', query: { tab: 'reviews' } })
  } else if (command === 'subscriptions') {
    await router.push({ name: 'shop-profile', query: { tab: 'subscriptions' } })
  } else if (command === 'messages') {
    await router.push({ name: 'shop-profile', query: { tab: 'messages' } })
  } else if (command === 'logout') {
    await auth.logout()
    cart.clear()
    health.clear()
    await router.replace('/login')
  }
}

onMounted(() => {
  cart.refresh()
  health.ensureLoaded()
  refreshUnread(true)
  loadCurrentShop()
  onScroll()
  window.addEventListener('scroll', onScroll, { passive: true })
  window.addEventListener('beforeinstallprompt', onBeforeInstall)
})

watch(
  () => route.params.shopId,
  () => loadCurrentShop(),
)

watch(
  () => auth.user?.id,
  () => {
    cart.refresh()
    health.ensureLoaded()
    refreshUnread(true)
  },
)

watch(
  () => cart.bumpSeq,
  (seq) => {
    if (seq === 0) return
    cartBumping.value = true
    if (bumpTimer !== undefined) window.clearTimeout(bumpTimer)
    bumpTimer = window.setTimeout(() => {
      cartBumping.value = false
    }, 360)
  },
)

onUnmounted(() => {
  if (bumpTimer !== undefined) window.clearTimeout(bumpTimer)
  window.removeEventListener('scroll', onScroll)
  window.removeEventListener('beforeinstallprompt', onBeforeInstall)
})

watch(
  () => route.fullPath,
  () => {
    refreshUnread()
  },
)
</script>

<template>
  <div class="shop-shell" :class="{ 'without-tabbar': !showTabbar }">
    <header class="shop-header" :class="{ scrolled }">
      <div class="header-inner">
        <div class="brand-group">
          <RouterLink :to="homePath" class="brand">
            {{ brandName }}
          </RouterLink>
          <RouterLink v-if="shopId" to="/shops" class="shop-switch-pill">切换店铺</RouterLink>
        </div>

        <nav class="main-nav">
          <RouterLink :to="homePath">首页</RouterLink>
          <RouterLink :to="menuPath">今日菜单</RouterLink>
          <RouterLink v-if="shopId && (isConsumer || !auth.user)" :to="planPath">
            营养订阅
          </RouterLink>
          <RouterLink :to="productsPath">全部商品</RouterLink>
          <RouterLink to="/shops">切换店铺</RouterLink>
        </nav>

        <div class="search-box">
          <el-input
            v-model="keyword"
            :placeholder="shopId ? '搜索本店沙拉、谷物碗、饮品…' : '全站搜索轻食菜品或店铺…'"
            clearable
            @keyup.enter="submitSearch"
          >
            <template #prefix>
              <el-icon><Search /></el-icon>
            </template>
          </el-input>
          <el-button type="primary" @click="submitSearch">搜索</el-button>
        </div>

        <div class="header-actions">
          <button
            v-if="isConsumer"
            type="button"
            class="cart-link"
            :class="{ bumping: cartBumping }"
            @click="cart.openDrawer()"
          >
            <el-badge :value="cart.count" :hidden="cart.count === 0" :max="99">
              <el-icon :size="21"><ShoppingCart /></el-icon>
            </el-badge>
            <span>购物车</span>
          </button>

          <el-dropdown v-if="isConsumer" trigger="click" @command="handleCommand">
            <span class="user-trigger">
              <el-icon><User /></el-icon>
              {{ auth.user?.nickname }}
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                <el-dropdown-item command="orders">我的订单</el-dropdown-item>
                <el-dropdown-item command="after-sales">我的售后</el-dropdown-item>
                <el-dropdown-item command="reviews">我的评价</el-dropdown-item>
                <el-dropdown-item command="subscriptions">我的订阅</el-dropdown-item>
                <el-dropdown-item command="messages">
                  站内消息{{ unread > 0 ? `（${unread}）` : '' }}
                </el-dropdown-item>
                <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>

          <el-button v-else-if="auth.user" type="primary" plain @click="router.push(auth.homePath)">
            进入后台
          </el-button>
          <el-button v-else type="primary" plain @click="goLogin">登录 / 注册</el-button>

          <el-button v-if="canInstall" text class="install-app" @click="installApp">
            <el-icon><Download /></el-icon>
            <span class="install-label">安装</span>
          </el-button>
        </div>
      </div>
    </header>

    <main class="shop-main">
      <RouterView />
    </main>

    <footer class="shop-footer">
      <div>
        <strong>{{ brandName }}</strong>
        <span>{{ shopId ? '本店商品 · 本店结算' : '多店商城 · 选择你喜欢的店铺' }}</span>
      </div>
      <span>© 2026 轻食商城</span>
    </footer>

    <nav v-if="showTabbar" class="mobile-tabbar" aria-label="底部导航">
      <RouterLink
        v-for="tab in tabs"
        :key="tab.path"
        :to="tab.path"
        class="tab-item"
        :class="{ active: isTabActive(tab) }"
      >
        <span class="tab-icon">
          <el-icon :size="21"><component :is="tab.icon" /></el-icon>
          <span v-if="tab.path === '/shop/cart' && cart.count > 0" class="tab-badge">
            {{ cart.count > 99 ? '99+' : cart.count }}
          </span>
        </span>
        <span>{{ tab.label }}</span>
      </RouterLink>
    </nav>
    <MiniCartDrawer />
  </div>
</template>

<style scoped>
.shop-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background:
    radial-gradient(ellipse 80% 420px at 50% -80px, rgba(31, 111, 92, 0.065), transparent 72%),
    var(--surface-canvas);
}

.shop-header {
  position: sticky;
  top: 0;
  z-index: 20;
  background: var(--surface-glass);
  border-bottom: 1px solid transparent;
  backdrop-filter: blur(14px);
  -webkit-backdrop-filter: blur(14px);
  transition:
    box-shadow 0.24s var(--ease-out),
    border-color 0.24s var(--ease-out),
    background 0.24s var(--ease-out);
}

.shop-header.scrolled {
  background: rgba(246, 243, 234, 0.92);
  border-bottom-color: rgba(21, 77, 64, 0.09);
  box-shadow: var(--shadow-sm);
}

.header-inner {
  width: min(1200px, calc(100% - 40px));
  margin: 0 auto;
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 13px 0;
}

.brand-group {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  flex: 0 0 auto;
}

.brand {
  display: inline-flex;
  align-items: center;
  font-family: var(--font-serif);
  font-size: 21px;
  font-weight: 700;
  letter-spacing: 0.04em;
  color: var(--ink);
}

.shop-switch-pill {
  display: inline-flex;
  align-items: center;
  padding: 4px 10px;
  font-size: 11px;
  font-weight: 600;
  color: var(--brand-deep);
  background: var(--surface-tint);
  border: 1px solid rgba(21, 77, 64, 0.14);
  border-radius: var(--radius-pill);
  transition:
    background 0.2s var(--ease-out),
    border-color 0.2s var(--ease-out);
}

.shop-switch-pill:hover {
  background: #e3ece7;
  border-color: rgba(21, 77, 64, 0.28);
}

.main-nav {
  display: flex;
  align-items: center;
  gap: 6px;
  flex: 0 0 auto;
}

.main-nav a {
  padding: 6px 12px;
  font-size: 13px;
  font-weight: 500;
  color: var(--muted);
  border-radius: var(--radius-pill);
  transition:
    color 0.2s var(--ease-out),
    background 0.2s var(--ease-out);
}

.main-nav a:hover {
  color: var(--brand);
  background: rgba(31, 111, 92, 0.06);
}

.main-nav a.router-link-active {
  color: var(--brand-deep);
  font-weight: 600;
  background: rgba(31, 111, 92, 0.11);
}

.search-box {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 1 1 260px;
  max-width: 420px;
  margin-left: auto;
}

.search-box :deep(.el-input__wrapper) {
  border-radius: 999px;
  background: #fbfaf6;
}

.search-box :deep(.el-button) {
  border-radius: 999px;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 16px;
  flex: 0 0 auto;
}

.cart-link {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 4px 8px;
  font: inherit;
  font-size: 13px;
  color: var(--ink);
  background: transparent;
  border: 0;
  border-radius: var(--radius-pill);
  cursor: pointer;
  transition:
    color 0.2s var(--ease-out),
    transform 0.25s var(--ease-out);
}

.cart-link:hover {
  color: var(--brand);
}

.cart-link.bumping {
  transform: scale(1.12);
  color: var(--brand);
}

.user-trigger {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: var(--ink);
  cursor: pointer;
  outline: none;
}

.shop-main {
  width: min(1200px, calc(100% - 40px));
  margin: 0 auto;
  flex: 1;
  padding: 34px 0 64px;
}

.install-app,
.mobile-tabbar {
  display: none;
}

.mobile-tabbar {
  position: fixed;
  right: 0;
  bottom: 0;
  left: 0;
  z-index: 40;
  display: none;
  align-items: stretch;
  justify-content: space-around;
  padding: 5px 8px calc(5px + env(safe-area-inset-bottom));
  background: rgba(251, 250, 246, 0.96);
  border-top: 1px solid var(--line);
  box-shadow: 0 -8px 24px rgba(31, 55, 47, 0.06);
  backdrop-filter: blur(16px);
}

.tab-item {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  padding: 5px 0 3px;
  font-size: 10px;
  color: var(--muted);
  border-radius: 10px;
  transition: color 0.18s ease, background 0.18s ease;
}

.tab-item.active {
  color: var(--brand);
  background: #e8f1ee;
}

.tab-icon {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
}

.tab-badge {
  position: absolute;
  top: -5px;
  right: -10px;
  min-width: 15px;
  height: 15px;
  padding: 0 4px;
  font-size: 9px;
  line-height: 15px;
  text-align: center;
  color: #fffaf0;
  background: #c0392b;
  border-radius: 999px;
}

.shop-footer {
  width: min(1200px, calc(100% - 40px));
  margin: 0 auto;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  padding: 24px 0 30px;
  font-size: 11px;
  color: #9a9587;
  border-top: 1px solid var(--line);
}

.shop-footer div {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.shop-footer strong {
  font-size: 14px;
  color: var(--ink);
}

@media (max-width: 980px) {
  .main-nav {
    display: none;
  }

  .header-inner {
    flex-wrap: wrap;
    gap: 12px;
  }

  .brand-group {
    margin-right: auto;
  }

  .search-box {
    order: 3;
    flex-basis: 100%;
    max-width: none;
    margin-left: 0;
  }

  .header-actions {
    gap: 12px;
  }
}

@media (max-width: 720px) {
  .install-app {
    display: inline-flex;
    padding: 4px 2px;
  }

  .mobile-tabbar {
    display: flex;
  }

  .shop-main {
    width: calc(100% - 28px);
    padding-bottom: calc(84px + env(safe-area-inset-bottom));
  }

  .without-tabbar .shop-main {
    padding-bottom: calc(24px + env(safe-area-inset-bottom));
  }

  .shop-footer {
    display: none;
  }
}

@media (max-width: 560px) {
  .header-inner {
    width: calc(100% - 28px);
  }

  .install-label {
    display: none;
  }

  .brand {
    font-size: 18px;
  }

  .shop-switch-pill {
    padding: 3px 8px;
    font-size: 10px;
  }

  .cart-link span {
    display: none;
  }

  .search-box :deep(.el-button) {
    display: none;
  }

  .shop-main,
  .shop-footer {
    width: calc(100% - 28px);
  }

  .shop-main {
    padding-top: 22px;
  }

  .shop-footer {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
