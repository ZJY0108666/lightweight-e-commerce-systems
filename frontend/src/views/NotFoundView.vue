<script setup lang="ts">
import { useRouter } from 'vue-router'

const router = useRouter()
</script>

<template>
  <div class="not-found">
    <p class="code">404</p>
    <h1>页面不存在</h1>
    <p class="copy">请返回登录页，或从你的角色入口重新进入。</p>
    <el-button type="primary" @click="router.replace('/login')">返回登录</el-button>
  </div>
</template>

<style scoped>
.not-found {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  padding: 24px;
  text-align: center;
  background: var(--paper);
}

.code {
  margin: 0;
  font-family: var(--mono);
  font-size: 14px;
  letter-spacing: 0.3em;
  color: var(--accent);
}

h1 {
  margin: 12px 0 0;
  font-size: 34px;
  letter-spacing: -0.02em;
}

.copy {
  margin: 12px 0 24px;
  font-size: 14px;
  color: var(--muted);
}
</style>
