<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { SwitchButton } from '@element-plus/icons-vue'
import { healthApi } from '../api/auth'
import { useAuthStore } from '../stores/auth'
import type { HealthInfo } from '../types'

interface Props {
  title: string
  subtitle: string
  next: string[]
}

defineProps<Props>()

const auth = useAuthStore()
const router = useRouter()

const health = ref<HealthInfo | null>(null)
const healthError = ref('')
const loggingOut = ref(false)

const roleKey = computed(() => (auth.user?.role ?? 'CONSUMER').toLowerCase())
const healthTime = computed(() =>
  health.value ? new Date(health.value.time).toLocaleString('zh-CN', { hour12: false }) : '',
)

onMounted(async () => {
  try {
    health.value = await healthApi()
  } catch (e) {
    healthError.value = e instanceof Error ? e.message : '后端未连接'
  }
})

async function handleLogout() {
  loggingOut.value = true
  try {
    await auth.logout()
  } finally {
    loggingOut.value = false
    await router.replace('/login')
  }
}
</script>

<template>
  <div class="role-page" :class="`role-${roleKey}`">
    <header class="topbar">
      <div class="brand">
        轻食小铺
        <span>LIGHTWEIGHT COMMERCE</span>
      </div>
      <div class="topbar-right">
        <span class="role-badge">{{ auth.user?.roleLabel }}</span>
        <span class="user-name">{{ auth.user?.nickname }}</span>
        <el-button text :loading="loggingOut" @click="handleLogout">
          <el-icon><SwitchButton /></el-icon>
          退出
        </el-button>
      </div>
    </header>

    <main class="role-main">
      <section class="hero">
        <div class="hero-copy">
          <p class="eyebrow">M0 · 角色入口</p>
          <h1>{{ title }}</h1>
          <p class="subtitle">{{ subtitle }}</p>
        </div>
        <div class="hero-badges">
          <span>登录与会话</span>
          <span>RBAC</span>
          <span>状态机</span>
          <span>种子数据</span>
        </div>
      </section>

      <div class="content-grid">
        <section class="panel">
          <div class="panel-heading">
            <p class="panel-kicker">NEXT</p>
            <h2>本角色下一步</h2>
          </div>
          <ul class="next-list">
            <li v-for="item in next" :key="item">
              <span class="dot"></span>
              {{ item }}
            </li>
          </ul>
          <p class="panel-note">M1–M3 按批次开放；当前 M0 只验证身份、会话与权限。</p>
        </section>

        <section class="panel">
          <div class="panel-heading">
            <p class="panel-kicker">CHECK</p>
            <h2>系统检查</h2>
          </div>
          <dl class="check-list">
            <div>
              <dt>后端</dt>
              <dd>
                <span class="status-dot" :class="{ ok: health, bad: healthError }"></span>
                {{ health ? '已连接' : healthError || '检查中…' }}
              </dd>
            </div>
            <div>
              <dt>账号</dt>
              <dd>{{ auth.user?.username }}</dd>
            </div>
            <div>
              <dt>角色</dt>
              <dd>{{ auth.user?.roleLabel }}</dd>
            </div>
            <div>
              <dt>会话</dt>
              <dd>服务端 Session</dd>
            </div>
          </dl>
          <p v-if="health" class="health-time">服务时间：{{ healthTime }}</p>
        </section>
      </div>

      <section class="roadmap">
        <div class="roadmap-heading">
          <p class="panel-kicker">DONE</p>
          <h2>M0 已完成</h2>
        </div>
        <div class="roadmap-grid">
          <div>
            <strong>01</strong>
            <span>三角色登录与 BCrypt 密码</span>
          </div>
          <div>
            <strong>02</strong>
            <span>服务端会话与禁用账号校验</span>
          </div>
          <div>
            <strong>03</strong>
            <span>7 订单 + 8 售后状态转移表</span>
          </div>
          <div>
            <strong>04</strong>
            <span>角色路由守卫与越权拦截</span>
          </div>
        </div>
      </section>
    </main>

    <footer class="role-footer">轻量级电商系统 · 课程演示 · 数据均为虚构</footer>
  </div>
</template>

<style scoped>
.role-page {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background:
    radial-gradient(circle at 6% 0%, rgba(224, 154, 92, 0.1), transparent 30%),
    radial-gradient(circle at 94% 12%, rgba(31, 111, 92, 0.1), transparent 34%),
    var(--paper);
}

.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  width: min(1180px, calc(100% - 48px));
  margin: 0 auto;
  padding: 22px 0;
  border-bottom: 1px solid var(--line);
}

.brand {
  display: flex;
  align-items: baseline;
  gap: 12px;
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 0.06em;
}

.brand span {
  font-size: 9px;
  font-weight: 500;
  letter-spacing: 0.2em;
  color: var(--muted);
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.role-badge {
  padding: 5px 10px;
  font-size: 11px;
  letter-spacing: 0.06em;
  color: var(--brand);
  background: #e8f1ee;
  border: 1px solid #cfe2dc;
  border-radius: 999px;
}

.user-name {
  font-size: 13px;
  color: var(--muted);
}

.role-main {
  width: min(1180px, calc(100% - 48px));
  margin: 0 auto;
  padding: 44px 0 56px;
}

.hero {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 32px;
  padding: 44px;
  color: #f6f1e6;
  background:
    radial-gradient(circle at 84% 16%, rgba(232, 178, 122, 0.28), transparent 32%),
    linear-gradient(145deg, #133f35, #1b5748 60%, #164537);
  border-radius: 24px;
  box-shadow: 0 20px 50px rgba(24, 62, 51, 0.18);
}

.hero h1 {
  margin: 0;
  font-size: clamp(32px, 4vw, 52px);
  line-height: 1.08;
  letter-spacing: -0.03em;
}

.hero .eyebrow {
  color: #e8b27a;
}

.subtitle {
  max-width: 600px;
  margin: 16px 0 0;
  font-size: 14px;
  line-height: 1.8;
  color: rgba(246, 241, 230, 0.72);
}

.hero-badges {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 8px;
  max-width: 280px;
}

.hero-badges span {
  padding: 6px 10px;
  font-size: 11px;
  letter-spacing: 0.04em;
  color: rgba(246, 241, 230, 0.82);
  border: 1px solid rgba(246, 241, 230, 0.22);
  border-radius: 999px;
}

.content-grid {
  display: grid;
  grid-template-columns: 1.15fr 0.85fr;
  gap: 20px;
  margin-top: 20px;
}

.panel {
  padding: 28px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.panel-kicker {
  margin: 0 0 8px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.panel h2,
.roadmap h2 {
  margin: 0;
  font-size: 20px;
  letter-spacing: -0.01em;
}

.next-list {
  display: grid;
  gap: 12px;
  margin: 24px 0 0;
  padding: 0;
  list-style: none;
}

.next-list li {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 14px;
  color: var(--ink);
}

.dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--brand);
  box-shadow: 0 0 0 4px rgba(31, 111, 92, 0.1);
}

.panel-note {
  margin: 22px 0 0;
  padding-top: 16px;
  font-size: 12px;
  line-height: 1.7;
  color: var(--muted);
  border-top: 1px solid var(--line);
}

.check-list {
  display: grid;
  gap: 0;
  margin: 18px 0 0;
}

.check-list div {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 11px 0;
  border-bottom: 1px solid rgba(227, 222, 209, 0.7);
}

.check-list div:last-child {
  border-bottom: 0;
}

.check-list dt {
  font-size: 12px;
  color: var(--muted);
}

.check-list dd {
  display: flex;
  align-items: center;
  gap: 7px;
  margin: 0;
  font-family: var(--mono);
  font-size: 12px;
  color: var(--ink);
}

.status-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #c6a15b;
}

.status-dot.ok {
  background: #2e8b6f;
}

.status-dot.bad {
  background: #b44935;
}

.health-time {
  margin: 14px 0 0;
  font-size: 11px;
  color: #9a9587;
}

.roadmap {
  margin-top: 20px;
  padding: 28px;
  background: rgba(255, 255, 255, 0.42);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.roadmap-heading {
  margin-bottom: 20px;
}

.roadmap-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.roadmap-grid div {
  display: grid;
  gap: 10px;
  padding: 16px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 12px;
}

.roadmap-grid strong {
  font-family: var(--mono);
  font-size: 12px;
  color: var(--accent);
}

.roadmap-grid span {
  font-size: 13px;
  line-height: 1.6;
  color: var(--ink);
}

.role-footer {
  width: min(1180px, calc(100% - 48px));
  margin: auto auto 0;
  padding: 22px 0 26px;
  font-size: 11px;
  letter-spacing: 0.06em;
  color: #9a9587;
  border-top: 1px solid var(--line);
}

@media (max-width: 900px) {
  .hero {
    align-items: flex-start;
    flex-direction: column;
    padding: 28px;
  }

  .hero-badges {
    justify-content: flex-start;
    max-width: none;
  }

  .content-grid {
    grid-template-columns: 1fr;
  }

  .roadmap-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 560px) {
  .topbar {
    align-items: flex-start;
    flex-direction: column;
  }

  .topbar-right {
    width: 100%;
    justify-content: space-between;
  }

  .user-name {
    display: none;
  }

  .roadmap-grid {
    grid-template-columns: 1fr;
  }
}
</style>
