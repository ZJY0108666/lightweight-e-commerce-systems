<script setup lang="ts">
import { ref } from 'vue'
import { Stamp } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { checkInPickupByCode } from '../api/pickup'

const emit = defineEmits<{
  'checked-in': []
}>()

const code = ref('')
const checking = ref(false)

async function submit() {
  const trimmed = code.value.trim()
  if (!trimmed) {
    ElMessage.warning('请输入取餐码')
    return
  }
  checking.value = true
  try {
    const result = await checkInPickupByCode(trimmed)
    ElMessage.success(
      `核销成功：${result.userNickname} · ${result.spuTitle} × ${result.quantity}（${result.pickupSlot}）`,
    )
    code.value = ''
    window.dispatchEvent(new CustomEvent('merchant:orders-changed'))
    emit('checked-in')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '取餐码核销失败')
  } finally {
    checking.value = false
  }
}
</script>

<template>
  <section class="quick-pickup-bar" aria-label="取餐码快速核销">
    <div class="bar-label">
      <span class="bar-icon"><el-icon><Stamp /></el-icon></span>
      <div>
        <strong>取餐码快速核销</strong>
        <small>输入顾客取餐码回车，立即完成自提核销</small>
      </div>
    </div>
    <div class="bar-form">
      <el-input
        v-model="code"
        placeholder="输入取餐码，如 Q001"
        clearable
        @keyup.enter="submit"
      />
      <el-button type="primary" :loading="checking" @click="submit">核销</el-button>
    </div>
  </section>
</template>

<style scoped>
.quick-pickup-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 14px 18px;
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.1);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-xs);
}

.bar-label {
  display: flex;
  align-items: center;
  gap: 10px;
}

.bar-icon {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  flex: 0 0 auto;
  color: var(--brand-deep);
  background: #e8f3ee;
  border-radius: 10px;
}

.bar-label strong {
  display: block;
  font-size: 14px;
  color: var(--ink);
}

.bar-label small {
  font-size: 12px;
  color: var(--muted);
}

.bar-form {
  display: flex;
  align-items: center;
  gap: 8px;
  width: min(100%, 320px);
}
</style>
