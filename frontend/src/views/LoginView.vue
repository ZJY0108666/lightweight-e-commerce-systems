<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowRight, Lock, User } from '@element-plus/icons-vue'
import { useAuthStore } from '../stores/auth'
import { passwordError } from '../utils/password'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const form = reactive({
  username: '',
  password: '',
})
const error = ref('')
const registerVisible = ref(false)
const registerError = ref('')
const registering = ref(false)
const registerForm = reactive({
  username: '',
  nickname: '',
  password: '',
  confirm: '',
  phone: '',
})

async function handleLogin() {
  error.value = ''
  if (!form.username.trim() || !form.password) {
    error.value = '请输入用户名和密码'
    return
  }

  try {
    await auth.login(form.username.trim(), form.password)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : auth.homePath
    await router.replace(redirect)
  } catch (e) {
    error.value = e instanceof Error ? e.message : '登录失败，请稍后重试'
  }
}

function openRegister() {
  registerError.value = ''
  registerForm.username = ''
  registerForm.nickname = ''
  registerForm.password = ''
  registerForm.confirm = ''
  registerForm.phone = ''
  registerVisible.value = true
}

async function handleRegister() {
  registerError.value = ''
  if (!registerForm.username.trim() || !registerForm.nickname.trim() || !registerForm.password) {
    registerError.value = '请填写用户名、昵称和密码'
    return
  }
  const pwdError = passwordError(registerForm.password)
  if (pwdError) {
    registerError.value = pwdError
    return
  }
  if (registerForm.password !== registerForm.confirm) {
    registerError.value = '两次输入的密码不一致'
    return
  }

  registering.value = true
  try {
    await auth.register({
      username: registerForm.username.trim(),
      nickname: registerForm.nickname.trim(),
      password: registerForm.password,
      phone: registerForm.phone.trim() || undefined,
    })
    registerVisible.value = false
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : auth.homePath
    await router.replace(redirect)
  } catch (e) {
    registerError.value = e instanceof Error ? e.message : '注册失败，请稍后重试'
  } finally {
    registering.value = false
  }
}

function goShop() {
  router.push('/shops')
}
</script>

<template>
  <div class="login-page">
    <section class="brand-panel">
      <div class="brand-top">
        <div class="brand-mark">轻食商城</div>
        <p class="brand-kicker">LIGHTWEIGHT COMMERCE</p>
      </div>

      <div class="brand-copy">
        <h1>一套能讲清楚的<br />电商闭环。</h1>
        <p>
          消费者、商家、管理员三角色；7 个订单状态、8 个售后状态；
          从下单到评价，每一步都能追踪。
        </p>
        <ul class="brand-points">
          <li>多商家店铺，租户数据隔离</li>
          <li>三种售后：仅退款 / 退货退款 / 换货</li>
          <li>订单、售后与评价全链路可追踪</li>
        </ul>
      </div>
    </section>

    <section class="login-panel">
      <div class="login-card">
        <div class="login-heading">
          <p class="eyebrow">SIGN IN</p>
          <h2>登录工作台</h2>
          <p class="login-subtitle">请输入账号密码，进入对应角色端。</p>
        </div>

        <form class="login-form" @submit.prevent="handleLogin">
          <div class="field">
            <span class="field-label">用户名</span>
            <el-input
              v-model="form.username"
              size="large"
              placeholder="请输入用户名"
              autocomplete="username"
              clearable
            >
              <template #prefix>
                <el-icon><User /></el-icon>
              </template>
            </el-input>
          </div>

          <div class="field">
            <span class="field-label">密码</span>
            <el-input
              v-model="form.password"
              type="password"
              size="large"
              placeholder="请输入密码"
              autocomplete="current-password"
              show-password
            >
              <template #prefix>
                <el-icon><Lock /></el-icon>
              </template>
            </el-input>
          </div>

          <p v-if="error" class="form-error">{{ error }}</p>

          <el-button
            type="primary"
            size="large"
            native-type="submit"
            :loading="auth.loading"
            class="submit-button"
          >
            进入系统
            <el-icon class="submit-icon"><ArrowRight /></el-icon>
          </el-button>
        </form>

        <div class="login-links">
          <button type="button" class="text-button" @click="openRegister">注册消费者账号</button>
          <span class="link-sep">·</span>
          <button type="button" class="text-button" @click="goShop">游客先逛逛</button>
        </div>

      </div>
    </section>

    <el-dialog v-model="registerVisible" title="注册消费者账号" width="440px" destroy-on-close>
      <form class="register-form" @submit.prevent="handleRegister">
        <div class="field">
          <span class="field-label">用户名</span>
          <el-input v-model="registerForm.username" size="large" placeholder="4—20 位字母、数字或下划线" maxlength="20" />
        </div>
        <div class="field">
          <span class="field-label">昵称</span>
          <el-input v-model="registerForm.nickname" size="large" placeholder="展示用昵称" maxlength="30" />
        </div>
        <div class="field">
          <span class="field-label">手机号（可选）</span>
          <el-input v-model="registerForm.phone" size="large" placeholder="用于个人中心展示，可留空" maxlength="20" />
        </div>
        <div class="field">
          <span class="field-label">密码</span>
          <el-input v-model="registerForm.password" type="password" size="large" show-password placeholder="8—30 位，含字母和数字" />
        </div>
        <div class="field">
          <span class="field-label">确认密码</span>
          <el-input v-model="registerForm.confirm" type="password" size="large" show-password placeholder="再次输入密码" />
        </div>
        <p v-if="registerError" class="form-error">{{ registerError }}</p>
      </form>
      <template #footer>
        <el-button @click="registerVisible = false">取消</el-button>
        <el-button type="primary" :loading="registering" @click="handleRegister">注册并登录</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  display: grid;
  grid-template-columns: minmax(0, 1.08fr) minmax(440px, 0.92fr);
  background: var(--paper);
}

.brand-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 56px 64px;
  color: #f6f1e6;
  background:
    radial-gradient(circle at 82% 18%, rgba(229, 154, 92, 0.34), transparent 34%),
    radial-gradient(circle at 18% 76%, rgba(115, 173, 145, 0.28), transparent 40%),
    linear-gradient(145deg, #133f35 0%, #1b5748 58%, #164537 100%);
  overflow: hidden;
}

.brand-panel::after {
  content: '';
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(255, 255, 255, 0.045) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.045) 1px, transparent 1px);
  background-size: 46px 46px;
  mask-image: linear-gradient(to bottom, rgba(0, 0, 0, 0.8), transparent 88%);
  pointer-events: none;
}

.brand-top,
.brand-copy {
  position: relative;
  z-index: 1;
}

.brand-mark {
  font-size: 22px;
  font-weight: 700;
  letter-spacing: 0.08em;
}

.brand-kicker {
  margin: 8px 0 0;
  font-size: 11px;
  letter-spacing: 0.28em;
  color: rgba(246, 241, 230, 0.62);
}

.brand-copy {
  max-width: 560px;
  margin: 72px 0;
}

.eyebrow {
  margin: 0 0 14px;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.brand-panel .eyebrow {
  color: #e8b27a;
}

.brand-copy h1 {
  margin: 0;
  font-size: clamp(42px, 5.4vw, 72px);
  line-height: 1.06;
  font-weight: 650;
  letter-spacing: -0.03em;
}

.brand-copy > p:not(.eyebrow) {
  max-width: 470px;
  margin: 28px 0 0;
  font-size: 15px;
  line-height: 1.9;
  color: rgba(246, 241, 230, 0.72);
}

.brand-points {
  display: grid;
  gap: 12px;
  margin: 32px 0 0;
  padding: 0;
  list-style: none;
}

.brand-points li {
  position: relative;
  padding-left: 22px;
  font-size: 14px;
  color: rgba(246, 241, 230, 0.82);
}

.brand-points li::before {
  content: '';
  position: absolute;
  left: 0;
  top: 7px;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #e8b27a;
  box-shadow: 0 0 0 4px rgba(232, 178, 122, 0.12);
}

.login-panel {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px;
}

.login-card {
  width: min(100%, 440px);
  padding: 40px;
  background: rgba(255, 255, 255, 0.88);
  border: 1px solid var(--line);
  border-radius: 24px;
  box-shadow: 0 24px 70px rgba(31, 55, 47, 0.1);
  backdrop-filter: blur(14px);
}

.login-heading h2 {
  margin: 0;
  font-size: 30px;
  letter-spacing: -0.02em;
  color: var(--ink);
}

.login-subtitle {
  margin: 10px 0 0;
  font-size: 14px;
  color: var(--muted);
}

.login-form {
  display: grid;
  gap: 18px;
  margin-top: 30px;
}

.field {
  display: grid;
  gap: 8px;
}

.field-label {
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.06em;
  color: var(--muted);
}

.form-error {
  margin: -4px 0 0;
  font-size: 13px;
  color: #b44935;
}

.submit-button {
  width: 100%;
  margin-top: 2px;
  height: 46px;
  border-radius: 12px;
  font-weight: 600;
  letter-spacing: 0.04em;
}

.submit-icon {
  margin-left: 8px;
}

.login-links {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  margin-top: 16px;
  font-size: 12px;
}

.text-button {
  padding: 0;
  font: inherit;
  color: var(--brand);
  background: transparent;
  border: 0;
  cursor: pointer;
}

.text-button:hover {
  text-decoration: underline;
}

.link-sep {
  color: #c6c0b2;
}

.register-form {
  display: grid;
  gap: 14px;
}

:deep(.el-input__wrapper) {
  padding: 4px 14px;
  border-radius: 10px;
  background: #fbfaf6;
  box-shadow: 0 0 0 1px var(--line) inset;
}

:deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px var(--brand) inset;
}

@media (max-width: 900px) {
  .login-page {
    grid-template-columns: 1fr;
  }

  .brand-panel {
    min-height: 280px;
    padding: 32px;
  }

  .brand-copy {
    margin: 36px 0 0;
  }

  .brand-copy h1 {
    font-size: 38px;
  }

  .brand-copy > p:not(.eyebrow),
  .brand-points {
    display: none;
  }

  .login-panel {
    padding: 24px;
  }

  .login-card {
    padding: 28px;
  }
}

@media (max-width: 560px) {
  .brand-panel {
    min-height: 150px;
    padding: 22px;
    border-radius: 0 0 22px 22px;
  }

  .brand-copy {
    margin: 14px 0 0;
  }

  .brand-copy h1 {
    font-size: 25px;
  }

  .login-panel {
    padding: 18px 16px calc(24px + env(safe-area-inset-bottom));
  }

  .login-card {
    padding: 22px 18px;
    border-radius: 18px;
  }

  .login-heading h2 {
    font-size: 24px;
  }
}
</style>
