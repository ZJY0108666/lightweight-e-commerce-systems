<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import { ArrowDown, Search, ShoppingCart, User } from '@element-plus/icons-vue'
import { fetchUnreadCount } from '../api/message'
import { useAuthStore } from '../stores/auth'
import { useCartStore } from '../stores/cart'

const auth = useAuthStore()
const cart = useCartStore()
const route = useRoute()
const router = useRouter()

const keyword = ref('')
const unread = ref(0)

async function refreshUnread() {
  if (!auth.user) {
    unread.value = 0
    return
  }
  try {
    unread.value = await fetchUnreadCount()
  } catch {
    unread.value = 0
  }
}

function submitSearch() {
  const q = keyword.value.trim()
  router.push({ name: 'shop-products', query: q ? { keyword: q } : {} })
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
    await router.replace('/login')
  }
}

onMounted(() => {
  cart.refresh()
  refreshUnread()
})

watch(
  () => route.fullPath,
  () => {
    cart.refresh()
    refreshUnread()
  },
)
</script>

<template>
  <div class="shop-shell">
    <header class="shop-header">
      <div class="header-inner">
        <RouterLink to="/shop" class="brand">
          轻食小铺
          <span>LIGHTWEIGHT COMMERCE</span>
        </RouterLink>

        <nav class="main-nav">
          <RouterLink to="/shop">首页</RouterLink>
          <RouterLink to="/shop/menu">今日菜单</RouterLink>
          <RouterLink to="/shop/products">全部商品</RouterLink>
        </nav>

        <div class="search-box">
          <el-input
            v-model="keyword"
            placeholder="搜索沙拉、谷物碗、饮品…"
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
          <RouterLink v-if="auth.user" to="/shop/cart" class="cart-link">
            <el-badge :value="cart.count" :hidden="cart.count === 0" :max="99">
              <el-icon :size="21"><ShoppingCart /></el-icon>
            </el-badge>
            <span>购物车</span>
          </RouterLink>

          <el-dropdown v-if="auth.user" trigger="click" @command="handleCommand">
            <span class="user-trigger">
              <el-icon><User /></el-icon>
              {{ auth.user.nickname }}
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

          <el-button v-else type="primary" plain @click="goLogin">登录 / 注册</el-button>
        </div>
      </div>
    </header>

    <main class="shop-main">
      <RouterView />
    </main>

    <footer class="shop-footer">
      <div>
        <strong>轻食小铺</strong>
        <span>新鲜、轻负担的日常餐食</span>
      </div>
      <span>© 2026 轻食小铺</span>
    </footer>
  </div>
</template>

<style scoped>
.shop-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--paper);
}

.shop-header {
  position: sticky;
  top: 0;
  z-index: 20;
  background: rgba(246, 243, 234, 0.92);
  border-bottom: 1px solid var(--line);
  backdrop-filter: blur(14px);
}

.header-inner {
  width: min(1200px, calc(100% - 40px));
  margin: 0 auto;
  display: flex;
  align-items: center;
  gap: 22px;
  padding: 15px 0;
}

.brand {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex: 0 0 auto;
  font-size: 20px;
  font-weight: 700;
  letter-spacing: 0.06em;
}

.brand span {
  font-size: 8px;
  font-weight: 500;
  letter-spacing: 0.2em;
  color: var(--muted);
}

.main-nav {
  display: flex;
  align-items: center;
  gap: 18px;
  flex: 0 0 auto;
}

.main-nav a {
  font-size: 13px;
  color: var(--muted);
  transition: color 0.18s ease;
}

.main-nav a:hover,
.main-nav a.router-link-active {
  color: var(--brand);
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
  font-size: 13px;
  color: var(--ink);
}

.cart-link:hover {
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

  .brand {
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

@media (max-width: 560px) {
  .header-inner {
    width: calc(100% - 28px);
  }

  .brand {
    font-size: 18px;
  }

  .brand span {
    display: none;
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
