<script setup lang="ts">
import MessagePanel from '../../components/MessagePanel.vue'
</script>

<template>
  <div class="messages-page">
    <header class="page-heading">
      <div>
        <p class="eyebrow">MESSAGE CENTER</p>
        <h1>消息中心</h1>
        <p class="heading-sub">订单、售后处理、评价和举报相关通知都在这里；未读消息会保留提醒。</p>
      </div>
    </header>

    <section class="panel">
      <MessagePanel />
    </section>
  </div>
</template>

<style scoped>
.messages-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.page-heading h1 {
  margin: 0;
  font-size: clamp(30px, 4vw, 44px);
  letter-spacing: -0.03em;
}

.eyebrow {
  margin: 0 0 9px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.heading-sub {
  margin: 12px 0 0;
  font-size: 13px;
  color: var(--muted);
}

.panel {
  padding: 24px;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 18px;
}
</style>
