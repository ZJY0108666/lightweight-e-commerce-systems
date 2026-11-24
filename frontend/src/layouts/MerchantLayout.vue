<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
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
import { fetchMerchantShop } from '../api/merchantCatalog'
import { fetchUnreadCount } from '../api/message'
import { useAuthStore } from '../stores/auth'
import type { MerchantShop } from '../types'
import { shopPath } from '../utils/shopRoute'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()
const passwordVisible = ref(false)
const unread = ref(0)
const shop = ref<MerchantShop | null>(null)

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

onMounted(() => {
  refreshUnread()
  loadShop()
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
    <header class="merchant-header">
      <div class="header-inner">
        <div class="brand">
          <el-icon :size="22"><Shop /></el-icon>
          <div>
            <strong>{{ shop?.name ?? '商家后台' }}</strong>
            <span>MERCHANT CONSOLE</span>
          </div>
        </div>

        <nav class="main-nav">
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
            <span v-if="unread > 0" class="nav-badge">{{ unread > 99 ? '99+' : unread }}</span>
          </RouterLink>
        </nav>

        <el-dropdown trigger="click" @command="handleCommand">
          <span class="user-trigger">
            <el-icon><User /></el-icon>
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

    <ChangePasswordDialog v-model="passwordVisible" />
  </div>
</template>

<style scoped>
.merchant-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background:
    radial-gradient(circle at 8% 0%, rgba(224, 154, 92, 0.08), transparent 28%),
    var(--paper);
}

.merchant-header {
  position: sticky;
  top: 0;
  z-index: 20;
  background: rgba(246, 243, 234, 0.94);
  border-bottom: 1px solid var(--line);
  backdrop-filter: blur(14px);
}

.header-inner {
  width: min(1360px, calc(100% - 40px));
  margin: 0 auto;
  display: flex;
  align-items: center;
  gap: 32px;
  padding: 15px 0;
}

.brand {
  display: flex;
  align-items: center;
  gap: 11px;
  color: var(--brand);
}

.brand div {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.brand strong {
  font-size: 18px;
  letter-spacing: 0.06em;
  color: var(--ink);
}

.brand span {
  font-size: 8px;
  letter-spacing: 0.2em;
  color: var(--muted);
}

.main-nav {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  margin-right: auto;
}

.main-nav a {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 10px;
  font-size: 12px;
  color: var(--muted);
  border-radius: 8px;
}

.main-nav a:hover,
.main-nav a.router-link-active {
  color: var(--brand);
  background: #e8f1ee;
}

.nav-badge {
  min-width: 16px;
  padding: 1px 5px;
  font-size: 10px;
  line-height: 1.4;
  text-align: center;
  color: #fff;
  background: #c0392b;
  border-radius: 999px;
}

.user-trigger {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  cursor: pointer;
  outline: none;
}

.merchant-main {
  width: min(1360px, calc(100% - 40px));
  margin: 0 auto;
  flex: 1;
  padding: 34px 0 64px;
}

.merchant-footer {
  width: min(1360px, calc(100% - 40px));
  margin: 0 auto;
  padding: 22px 0 28px;
  font-size: 11px;
  color: #9a9587;
  border-top: 1px solid var(--line);
}

@media (max-width: 980px) {
  .header-inner {
    flex-wrap: wrap;
    gap: 12px;
  }

  .main-nav {
    order: 3;
    flex-basis: 100%;
    margin-right: 0;
  }
}

@media (max-width: 600px) {
  .header-inner,
  .merchant-main,
  .merchant-footer {
    width: calc(100% - 28px);
  }

  .main-nav {
    display: none;
  }
}
</style>
