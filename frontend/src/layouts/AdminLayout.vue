<script setup lang="ts">
import { ref } from 'vue'
import { RouterLink, RouterView, useRouter } from 'vue-router'
import {
  ArrowDown,
  ChatLineSquare,
  DataAnalysis,
  Goods,
  House,
  Shop,
  Tickets,
  UserFilled,
} from '@element-plus/icons-vue'
import ChangePasswordDialog from '../components/ChangePasswordDialog.vue'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const router = useRouter()
const passwordVisible = ref(false)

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
    <header class="admin-header">
      <div class="header-inner">
        <div class="brand">
          <span class="brand-mark">EC</span>
          <div>
            <strong>平台管理台</strong>
            <span>ADMIN CONSOLE</span>
          </div>
        </div>

        <nav class="main-nav">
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

        <el-dropdown trigger="click" @command="handleCommand">
          <span class="user-trigger">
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

    <ChangePasswordDialog v-model="passwordVisible" />
  </div>
</template>

<style scoped>
.admin-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background:
    radial-gradient(circle at 90% 0%, rgba(31, 111, 92, 0.08), transparent 30%),
    var(--paper);
}

.admin-header {
  position: sticky;
  top: 0;
  z-index: 20;
  background: rgba(246, 243, 234, 0.94);
  border-bottom: 1px solid var(--line);
  backdrop-filter: blur(14px);
}

.header-inner {
  width: min(1320px, calc(100% - 40px));
  margin: 0 auto;
  display: flex;
  align-items: center;
  gap: 24px;
  padding: 13px 0;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: 0 0 auto;
}

.brand-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  font-family: var(--mono);
  font-size: 12px;
  font-weight: 700;
  color: #f6f1e6;
  background: var(--brand-deep);
  border-radius: 9px;
}

.brand div {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.brand strong {
  font-size: 16px;
  letter-spacing: 0.04em;
}

.brand span:last-child {
  font-size: 8px;
  letter-spacing: 0.18em;
  color: var(--muted);
}

.main-nav {
  display: flex;
  flex-wrap: wrap;
  gap: 3px;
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
.main-nav a.router-link-exact-active,
.main-nav a.router-link-active {
  color: var(--brand);
  background: #e8f1ee;
}

.user-trigger {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  cursor: pointer;
  outline: none;
}

.admin-main {
  width: min(1320px, calc(100% - 40px));
  margin: 0 auto;
  flex: 1;
  padding: 32px 0 60px;
}

.admin-footer {
  width: min(1320px, calc(100% - 40px));
  margin: 0 auto;
  padding: 20px 0 26px;
  font-size: 11px;
  color: #9a9587;
  border-top: 1px solid var(--line);
}

@media (max-width: 1000px) {
  .header-inner {
    flex-wrap: wrap;
    gap: 10px;
  }

  .main-nav {
    order: 3;
    flex-basis: 100%;
    margin-right: 0;
  }
}

@media (max-width: 600px) {
  .header-inner,
  .admin-main,
  .admin-footer {
    width: calc(100% - 28px);
  }

  .main-nav {
    display: none;
  }
}
</style>
