<script setup lang="ts">
import { computed, ref } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import {
  ArrowDown,
  ChatLineSquare,
  DataAnalysis,
  Goods,
  House,
  Shop,
  Tickets,
  User,
  UserFilled,
} from '@element-plus/icons-vue'
import ChangePasswordDialog from '../components/ChangePasswordDialog.vue'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()
const passwordVisible = ref(false)

const adminTitleMap: Record<string, string> = {
  'admin-home': '管理工作台',
  'admin-accounts': '账号管理',
  'admin-shops': '店铺管理',
  'admin-catalog': '分类 / 商品监管',
  'admin-orders': '订单 / 售后监管',
  'admin-reviews': '评价 / 举报处理',
  'admin-insights': '平台数据与日志',
}

const currentSectionTitle = computed(() => {
  const key = typeof route.name === 'string' ? route.name : ''
  return adminTitleMap[key] ?? '管理工作台'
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
  <div class="admin-shell">
    <aside class="admin-sidebar">
      <div class="sidebar-brand">
        <span class="brand-mark">EC</span>
        <div class="brand-meta">
          <strong>平台管理台</strong>
          <span>平台治理中心</span>
        </div>
      </div>

      <nav class="main-nav" aria-label="平台管理导航">
        <RouterLink to="/admin">
          <el-icon><House /></el-icon>
          工作台
        </RouterLink>
        <RouterLink to="/admin/accounts">
          <el-icon><UserFilled /></el-icon>
          账号管理
        </RouterLink>
        <RouterLink to="/admin/shops">
          <el-icon><Shop /></el-icon>
          店铺管理
        </RouterLink>
        <RouterLink to="/admin/catalog">
          <el-icon><Goods /></el-icon>
          分类 / 商品
        </RouterLink>
        <RouterLink to="/admin/orders">
          <el-icon><Tickets /></el-icon>
          订单 / 售后
        </RouterLink>
        <RouterLink to="/admin/reviews">
          <el-icon><ChatLineSquare /></el-icon>
          评价 / 举报
        </RouterLink>
        <RouterLink to="/admin/insights">
          <el-icon><DataAnalysis /></el-icon>
          数据 / 日志
        </RouterLink>
      </nav>
    </aside>

    <div class="console-body">
      <header class="admin-header">
        <div class="header-inner">
          <div class="breadcrumb">
            <span class="crumb-root">平台管理台</span>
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

      <main class="admin-main">
        <RouterView />
      </main>

      <footer class="admin-footer">
        轻量级电商系统 · 管理端 · 全量只读 + 治理动作；不改订单金额/状态、售后状态和评价原文
      </footer>
    </div>

    <ChangePasswordDialog v-model="passwordVisible" />
  </div>
</template>

<style scoped>
.admin-shell {
  min-height: 100vh;
  display: flex;
  background: var(--surface-admin);
}

.admin-sidebar {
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

.brand-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  flex: 0 0 auto;
  font-family: var(--mono);
  font-size: 13px;
  font-weight: 700;
  color: #132d26;
  background: #6ee7b7;
  border-radius: 10px;
}

.brand-meta {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.brand-meta strong {
  font-family: var(--font-serif);
  font-size: 16px;
  color: #f6f3ea;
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

.main-nav a.router-link-exact-active {
  color: #ffffff;
  font-weight: 600;
  background: rgba(110, 231, 183, 0.14);
}

.main-nav a.router-link-exact-active::before {
  content: '';
  position: absolute;
  top: 7px;
  bottom: 7px;
  left: 0;
  width: 3px;
  background: #6ee7b7;
  border-radius: 0 3px 3px 0;
}

.console-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.admin-header {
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

.admin-main {
  width: min(1240px, calc(100% - 48px));
  margin: 0 auto;
  flex: 1;
  padding: 28px 0 56px;
}

.admin-footer {
  width: min(1240px, calc(100% - 48px));
  margin: 0 auto;
  padding: 20px 0 26px;
  font-size: 12px;
  color: var(--muted);
  border-top: 1px solid #e2e8e4;
}

@media (max-width: 960px) {
  .admin-shell {
    flex-direction: column;
  }

  .admin-sidebar {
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

  .main-nav a.router-link-exact-active::before {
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
  .admin-main,
  .admin-footer {
    width: calc(100% - 28px);
  }
}
</style>
