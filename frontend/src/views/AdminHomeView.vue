<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ChatDotRound, DataAnalysis, Goods, Shop, Tickets, UserFilled } from '@element-plus/icons-vue'
import { fetchAdminOverview, fetchOperationLogs } from '../api/admin'
import type { AdminOverview, OperationLog } from '../types'
import { formatDateTime, formatPrice } from '../utils/format'

const router = useRouter()
const overview = ref<AdminOverview | null>(null)
const logs = ref<OperationLog[]>([])
const loading = ref(false)

onMounted(load)

async function load() {
  loading.value = true
  try {
    const [overviewData, logData] = await Promise.all([
      fetchAdminOverview(),
      fetchOperationLogs({ page: 1, size: 6 }),
    ])
    overview.value = overviewData
    logs.value = logData.items
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '工作台加载失败')
  } finally {
    loading.value = false
  }
}

const quickLinks = [
  { name: 'admin-accounts', label: '账号管理', desc: '消费者 / 商家账号禁用与恢复', icon: UserFilled },
  { name: 'admin-shops', label: '店铺管理', desc: '创建店铺、停用/启用与商家绑定', icon: Shop },
  { name: 'admin-catalog', label: '分类与商品监管', desc: '一级分类维护、强制下架与恢复', icon: Goods },
  { name: 'admin-orders', label: '订单与售后监管', desc: '全量订单 / 售后只读查看', icon: Tickets },
  { name: 'admin-reviews', label: '评价与举报处理', desc: '隐藏评价、处理举报、通知举报人', icon: ChatDotRound },
  { name: 'admin-insights', label: '平台数据与日志', desc: '聚合数据与治理动作追溯', icon: DataAnalysis },
]
</script>

<template>
  <div class="admin-home" v-loading="loading">
    <section class="hero">
      <div>
        <p class="eyebrow">PLATFORM GOVERNANCE</p>
        <h1>管理工作台</h1>
        <p class="hero-sub">
          全量只读 + 治理动作：可禁用账号、维护分类、强制下架商品、隐藏评价、处理举报并留痕；
          不修改订单金额、订单状态、售后状态或评价原文。
        </p>
      </div>
      <div class="hero-note">
        <span>多商家平台</span>
        <span>治理动作全部写入操作日志</span>
      </div>
    </section>

    <section v-if="overview" class="stat-grid">
      <article class="stat-card">
        <div class="stat-top">
          <span>消费者账号</span>
          <span class="stat-icon green"><el-icon><UserFilled /></el-icon></span>
        </div>
        <strong class="tabular-nums">{{ overview.consumers }}</strong>
        <small class="tabular-nums">商家 {{ overview.merchants }} · 禁用 {{ overview.disabledUsers }}</small>
      </article>
      <article class="stat-card">
        <div class="stat-top">
          <span>在售商品</span>
          <span class="stat-icon sage"><el-icon><Goods /></el-icon></span>
        </div>
        <strong class="tabular-nums">{{ overview.productsOnSale }}</strong>
        <small class="tabular-nums">已下架 {{ overview.productsOffSale }} · 强制下架 {{ overview.productsForcedOff }}</small>
      </article>
      <article class="stat-card">
        <div class="stat-top">
          <span>全量订单</span>
          <span class="stat-icon green"><el-icon><Tickets /></el-icon></span>
        </div>
        <strong class="tabular-nums">{{ overview.totalOrders }}</strong>
        <small class="tabular-nums">售后单 {{ overview.totalAfterSales }} · 收入 {{ formatPrice(overview.revenueCents) }}</small>
      </article>
      <article class="stat-card warning">
        <div class="stat-top">
          <span>待处理举报</span>
          <span class="stat-icon amber"><el-icon><ChatDotRound /></el-icon></span>
        </div>
        <strong class="tabular-nums">{{ overview.pendingReports }}</strong>
        <small class="tabular-nums">评价 {{ overview.totalReviews }} 条 · 已隐藏 {{ overview.hiddenReviews }} 条</small>
      </article>
    </section>

    <div class="home-grid">
      <section class="panel">
        <div class="panel-heading">
          <div>
            <p class="eyebrow">QUICK START</p>
            <h2>治理入口</h2>
          </div>
        </div>
        <div class="quick-grid">
          <button
            v-for="link in quickLinks"
            :key="link.name"
            type="button"
            class="quick-card"
            @click="router.push({ name: link.name })"
          >
            <el-icon :size="22"><component :is="link.icon" /></el-icon>
            <strong>{{ link.label }}</strong>
            <span>{{ link.desc }}</span>
          </button>
        </div>
      </section>

      <section class="panel">
        <div class="panel-heading">
          <div>
            <p class="eyebrow">RECENT AUDIT</p>
            <h2>最近治理动作</h2>
          </div>
          <el-button text size="small" @click="router.push({ name: 'admin-insights' })">
            查看全部
          </el-button>
        </div>
        <el-empty v-if="logs.length === 0" description="暂无治理动作" />
        <div v-else class="log-list">
          <div v-for="log in logs" :key="log.id" class="log-row">
            <el-tag size="small" effect="plain">{{ log.actionLabel }}</el-tag>
            <div class="log-main">
              <strong>{{ log.targetName || '—' }}</strong>
              <span>{{ log.operatorName }} · {{ formatDateTime(log.createdAt) }}</span>
            </div>
            <span v-if="log.reason" class="log-reason">{{ log.reason }}</span>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.admin-home {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.hero {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 28px;
  padding: 34px;
  color: #f6f1e6;
  background:
    radial-gradient(circle at 82% 10%, rgba(232, 178, 122, 0.24), transparent 34%),
    linear-gradient(145deg, #133f35, #1b5748 60%, #164537);
  border-radius: 22px;
  box-shadow: var(--shadow-md);
}

.hero .eyebrow {
  color: #e8b27a;
}

.hero h1 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: clamp(30px, 3.8vw, 44px);
  letter-spacing: -0.02em;
}

.hero-sub {
  max-width: 760px;
  margin: 14px 0 0;
  font-size: 13px;
  line-height: 1.8;
  color: rgba(246, 241, 230, 0.74);
}

.hero-note {
  display: flex;
  flex-direction: column;
  gap: 8px;
  flex: 0 0 auto;
  font-size: 11px;
  text-align: right;
  color: rgba(246, 241, 230, 0.72);
}

.eyebrow {
  margin: 0 0 8px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.stat-card {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 20px;
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-xs);
}

.stat-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.stat-icon {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  flex: 0 0 auto;
  border-radius: 9px;
  font-size: 15px;
}

.stat-icon.green {
  color: var(--brand-deep);
  background: #e8f3ee;
}

.stat-icon.amber {
  color: #b45b25;
  background: #fdf1e7;
}

.stat-icon.sage {
  color: #516b62;
  background: #edf2ef;
}

.stat-card.warning strong {
  color: #b45b25;
}

.stat-card span {
  font-size: 12px;
  color: var(--muted);
}

.stat-card strong {
  font-size: 30px;
  letter-spacing: -0.02em;
}

.stat-card small {
  font-size: 12px;
  color: var(--muted);
}

.home-grid {
  display: grid;
  grid-template-columns: 1.15fr 0.85fr;
  gap: 16px;
}

.panel {
  padding: 22px;
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-xs);
}

.panel-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}

.panel-heading h2 {
  margin: 0;
  font-size: 20px;
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.quick-card {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 7px;
  padding: 16px;
  font: inherit;
  text-align: left;
  color: var(--ink);
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 12px;
  cursor: pointer;
  transition: border-color 0.18s ease, transform 0.18s ease;
}

.quick-card:hover {
  border-color: var(--brand);
  transform: translateY(-2px);
}

.quick-card :deep(.el-icon) {
  color: var(--brand);
}

.quick-card strong {
  font-size: 13px;
}

.quick-card span {
  font-size: 11px;
  line-height: 1.6;
  color: var(--muted);
}

.log-list {
  display: flex;
  flex-direction: column;
}

.log-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 0;
  border-bottom: 1px solid var(--line);
}

.log-row:last-child {
  border-bottom: 0;
}

.log-main {
  display: flex;
  flex-direction: column;
  gap: 3px;
  flex: 1;
  min-width: 0;
}

.log-main strong {
  overflow: hidden;
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.log-main span {
  font-size: 10px;
  color: #9a9587;
}

.log-reason {
  max-width: 150px;
  overflow: hidden;
  font-size: 10px;
  color: var(--muted);
  text-overflow: ellipsis;
  white-space: nowrap;
}

@media (max-width: 1000px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .home-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .hero {
    align-items: flex-start;
    flex-direction: column;
    padding: 24px;
  }

  .hero-note {
    text-align: left;
  }

  .stat-grid,
  .quick-grid {
    grid-template-columns: 1fr;
  }
}
</style>
