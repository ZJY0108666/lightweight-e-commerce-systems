<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { fetchMessages, fetchUnreadCount, markAllMessagesRead, markMessageRead } from '../api/message'
import type { Message } from '../types'
import { formatDateTime } from '../utils/format'

const router = useRouter()

const type = ref('')
const messages = ref<Message[]>([])
const total = ref(0)
const page = ref(1)
const unread = ref(0)
const loading = ref(false)
const PAGE_SIZE = 10

const typeOptions = [
  { value: '', label: '全部' },
  { value: 'ORDER', label: '订单' },
  { value: 'AFTER_SALE', label: '售后' },
  { value: 'REVIEW', label: '评价' },
  { value: 'REPORT', label: '举报' },
  { value: 'SYSTEM', label: '系统' },
]

onMounted(() => {
  load()
  refreshUnread()
})

async function load() {
  loading.value = true
  try {
    const result = await fetchMessages(type.value, page.value, PAGE_SIZE)
    messages.value = result.items
    total.value = result.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '消息加载失败')
  } finally {
    loading.value = false
  }
}

async function refreshUnread() {
  try {
    unread.value = await fetchUnreadCount()
  } catch {
    unread.value = 0
  }
}

function changeType(value: string) {
  type.value = value
  page.value = 1
  load()
}

function changePage(next: number) {
  page.value = next
  load()
}

async function openMessage(message: Message) {
  try {
    if (!message.read) {
      const updated = await markMessageRead(message.id)
      message.read = updated.read
      unread.value = Math.max(0, unread.value - 1)
    }
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '标记已读失败')
  }
  if (message.link) {
    await router.push(message.link)
  }
}

async function markAll() {
  try {
    await markAllMessagesRead()
    messages.value = messages.value.map((item) => ({ ...item, read: true }))
    unread.value = 0
    ElMessage.success('已全部标记为已读')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '操作失败')
  }
}

function typeTag(typeValue: string): 'success' | 'warning' | 'info' | 'danger' | 'primary' {
  switch (typeValue) {
    case 'ORDER':
      return 'primary'
    case 'AFTER_SALE':
      return 'warning'
    case 'REVIEW':
      return 'success'
    case 'REPORT':
      return 'danger'
    default:
      return 'info'
  }
}
</script>

<template>
  <div class="message-panel" v-loading="loading">
    <div class="message-toolbar">
      <div class="type-tabs">
        <button
          v-for="option in typeOptions"
          :key="option.value"
          type="button"
          class="type-chip"
          :class="{ active: type === option.value }"
          @click="changeType(option.value)"
        >
          {{ option.label }}
        </button>
      </div>
      <div class="toolbar-right">
        <span class="unread-note">未读 {{ unread }} 条</span>
        <el-button text size="small" :disabled="unread === 0" @click="markAll">全部已读</el-button>
      </div>
    </div>

    <el-empty v-if="!loading && messages.length === 0" description="暂无站内消息">
      <p class="empty-hint">订单、售后、评价回复和举报处理结果会在这里通知你。</p>
    </el-empty>

    <div v-else class="message-list">
      <article
        v-for="message in messages"
        :key="message.id"
        class="message-card"
        :class="{ unread: !message.read }"
        @click="openMessage(message)"
      >
        <div class="message-top">
          <el-tag :type="typeTag(message.type)" size="small" effect="plain">
            {{ message.typeLabel }}
          </el-tag>
          <strong>{{ message.title }}</strong>
          <span class="message-time">{{ formatDateTime(message.createdAt) }}</span>
        </div>
        <p>{{ message.content }}</p>
        <div class="message-foot">
          <span v-if="!message.read" class="unread-dot">未读</span>
          <span v-if="message.link" class="link-note">点击查看详情 →</span>
        </div>
      </article>
    </div>

    <div v-if="total > PAGE_SIZE" class="pagination">
      <el-pagination
        background
        layout="prev, pager, next"
        :page-size="PAGE_SIZE"
        :total="total"
        :current-page="page"
        @current-change="changePage"
      />
    </div>
  </div>
</template>

<style scoped>
.message-panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-height: 160px;
}

.message-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.type-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.type-chip {
  padding: 6px 12px;
  font: inherit;
  font-size: 11px;
  color: var(--muted);
  background: transparent;
  border: 1px solid var(--line);
  border-radius: 999px;
  cursor: pointer;
}

.type-chip:hover,
.type-chip.active {
  color: #f6f1e6;
  background: var(--brand);
  border-color: var(--brand);
}

.toolbar-right {
  display: flex;
  align-items: center;
  gap: 8px;
}

.unread-note {
  font-size: 11px;
  color: var(--accent);
}

.message-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.message-card {
  padding: 14px 16px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 12px;
  cursor: pointer;
  transition: border-color 0.18s ease, background 0.18s ease;
}

.message-card:hover {
  border-color: var(--brand);
}

.message-card.unread {
  background: #f1f8f5;
  border-left: 3px solid var(--brand);
}

.message-top {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.message-top strong {
  font-size: 13px;
}

.message-time {
  margin-left: auto;
  font-size: 10px;
  color: #9a9587;
}

.message-card p {
  margin: 8px 0 0;
  font-size: 12px;
  line-height: 1.7;
  color: var(--muted);
}

.message-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 8px;
  font-size: 10px;
}

.unread-dot {
  color: var(--accent);
}

.link-note {
  color: var(--brand);
}

.empty-hint {
  margin: 0;
  font-size: 12px;
  color: var(--muted);
}

.pagination {
  display: flex;
  justify-content: center;
  padding-top: 4px;
}
</style>
