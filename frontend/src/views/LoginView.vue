<script setup lang="ts">
import { reactive, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ArrowRight } from '@element-plus/icons-vue'
import { useAuthStore } from '../stores/auth'
import { passwordError } from '../utils/password'
import { safeRedirect } from '../utils/redirect'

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
    const redirect = safeRedirect(route.query.redirect, auth.homePath)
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
    const redirect = safeRedirect(route.query.redirect, auth.homePath)
    await router.replace(redirect)
  } catch (e) {
    registerError.value = e instanceof Error ? e.message : '注册失败，请稍后重试'
  } finally {
    registering.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <a class="skip-link" href="#login-form">跳到登录表单</a>

    <main class="brand-stage">
      <header class="brand-lockup">
        <svg class="brand-mark" viewBox="0 0 40 40" aria-hidden="true">
          <path d="M6 21h28c0 7.73-6.27 14-14 14S6 28.73 6 21Z" fill="#1f6f5c" />
          <path d="M20 20C21.5 12.5 27 7 34 7c0 7-5.5 13-14 13Z" fill="#c97a43" />
        </svg>
        <div class="brand-name">
          <strong>轻食商城</strong>
          <span>QINGSHI MARKET</span>
        </div>
      </header>

      <section class="stage-copy">
        <p class="stage-kicker">每日现做 · 限量供应</p>
        <h1>
          把认真吃饭，<br />
          <span class="accent">变成一件轻松的事。</span>
        </h1>
        <p class="lede">
          今日菜单每天现做、售完即止；也可以提前订阅一周午餐，到店顺路自提。
          吃得认真，不必费力。
        </p>
      </section>

      <div class="collage">
        <figure class="dish dish-main">
          <img src="/products/quinoa-bowl.svg" alt="香煎鸡胸藜麦碗" />
        </figure>
        <figure class="dish dish-side">
          <img src="/products/shrimp-salad.svg" alt="鲜虾时蔬沙拉" />
        </figure>
        <figure class="dish dish-drink">
          <img src="/products/jasmine-tea.svg" alt="冷萃茉莉茶" />
        </figure>
        <div class="collage-note">
          <strong>每日现做</strong>
          <span>售完即止</span>
        </div>
      </div>

      <footer class="stage-points">
        <div>
          <strong>今日菜单</strong>
          <span>现做限量，售完即止</span>
        </div>
        <div>
          <strong>午餐订阅</strong>
          <span>按周预订，到店自提</span>
        </div>
        <div>
          <strong>营养档案</strong>
          <span>热量蛋白质，一目了然</span>
        </div>
      </footer>
    </main>

    <aside class="auth-panel">
      <div class="auth-inner">
        <header class="auth-head">
          <h2>欢迎回来</h2>
          <p>登录你的账户，继续今天的一餐。</p>
        </header>

        <form id="login-form" class="auth-form" @submit.prevent="handleLogin">
          <label class="field">
            <span class="field-label">用户名</span>
            <el-input
              v-model="form.username"
              size="large"
              placeholder="请输入用户名"
              autocomplete="username"
              clearable
            />
          </label>

          <label class="field">
            <span class="field-label">密码</span>
            <el-input
              v-model="form.password"
              type="password"
              size="large"
              placeholder="请输入密码"
              autocomplete="current-password"
              show-password
            />
          </label>

          <p v-if="error" class="form-error" role="alert">
            <span class="error-dot" aria-hidden="true">!</span>
            {{ error }}
          </p>

          <el-button
            type="primary"
            size="large"
            native-type="submit"
            :loading="auth.loading"
            class="submit-button"
          >
            登录
            <el-icon class="submit-icon"><ArrowRight /></el-icon>
          </el-button>
        </form>

        <div class="auth-links">
          <p class="register-line">
            还没有账号？
            <button type="button" class="text-button" @click="openRegister">创建一个</button>
          </p>
          <RouterLink to="/shops" class="guest-link">
            先逛逛，今天吃什么
            <el-icon><ArrowRight /></el-icon>
          </RouterLink>
        </div>

        <p class="auth-note">商家与管理员使用同一入口登录。</p>
      </div>
    </aside>

    <el-dialog
      v-model="registerVisible"
      class="register-dialog"
      modal-class="register-modal"
      title="创建账号"
      width="440px"
      destroy-on-close
    >
      <p class="dialog-intro">注册后即可下单、订阅与评价。</p>
      <form class="register-form" @submit.prevent="handleRegister">
        <label class="field">
          <span class="field-label">用户名</span>
          <el-input v-model="registerForm.username" size="large" placeholder="4—20 位字母、数字或下划线" maxlength="20" />
        </label>
        <label class="field">
          <span class="field-label">昵称</span>
          <el-input v-model="registerForm.nickname" size="large" placeholder="展示用昵称" maxlength="30" />
        </label>
        <label class="field">
          <span class="field-label">手机号（选填）</span>
          <el-input v-model="registerForm.phone" size="large" placeholder="用于个人中心展示，可留空" maxlength="20" />
        </label>
        <label class="field">
          <span class="field-label">密码</span>
          <el-input v-model="registerForm.password" type="password" size="large" show-password placeholder="8—30 位，含字母和数字" />
        </label>
        <label class="field">
          <span class="field-label">确认密码</span>
          <el-input v-model="registerForm.confirm" type="password" size="large" show-password placeholder="再次输入密码" />
        </label>
        <p v-if="registerError" class="form-error" role="alert">
          <span class="error-dot" aria-hidden="true">!</span>
          {{ registerError }}
        </p>
      </form>
      <template #footer>
        <el-button @click="registerVisible = false">取消</el-button>
        <el-button type="primary" :loading="registering" @click="handleRegister">创建并登录</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  min-height: 100dvh;
  display: grid;
  grid-template-columns: minmax(0, 1.12fr) minmax(420px, 0.88fr);
  background:
    radial-gradient(circle at 12% 8%, rgba(31, 111, 92, 0.07), transparent 46%),
    var(--surface-canvas);
  color: var(--ink);
}

.skip-link {
  position: fixed;
  top: 12px;
  left: 12px;
  z-index: 100;
  padding: 10px 16px;
  font-size: 13px;
  color: #fbf9f2;
  background: var(--brand-deep);
  border-radius: 8px;
  transform: translateY(-160%);
  transition: transform 0.2s ease;
}

.skip-link:focus-visible {
  transform: translateY(0);
}

/* ---------- 品牌侧 ---------- */

.brand-stage {
  position: relative;
  display: flex;
  flex-direction: column;
  padding: clamp(28px, 4vw, 52px) clamp(28px, 5vw, 76px) 28px;
  overflow: hidden;
  isolation: isolate;
}

.brand-stage::before {
  content: '';
  position: absolute;
  inset: 0;
  z-index: -1;
  pointer-events: none;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='120' height='120'%3E%3Cfilter id='n'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='0.8' numOctaves='2' stitchTiles='stitch'/%3E%3C/filter%3E%3Crect width='120' height='120' filter='url(%23n)' opacity='0.04'/%3E%3C/svg%3E");
}

.brand-lockup,
.stage-copy,
.collage,
.stage-points {
  position: relative;
  z-index: 1;
}

.brand-lockup {
  display: flex;
  align-items: center;
  gap: 12px;
  animation: fade-up 0.6s cubic-bezier(0.22, 1, 0.36, 1) both;
}

.brand-mark {
  width: 42px;
  height: 42px;
  flex: 0 0 auto;
}

.brand-name {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.brand-name strong {
  font-family: var(--font-serif);
  font-size: 19px;
  font-weight: 700;
  letter-spacing: 0.04em;
}

.brand-name span {
  font-size: 9px;
  font-weight: 600;
  letter-spacing: 0.26em;
  color: var(--muted);
}

.stage-copy {
  max-width: 640px;
  margin-top: clamp(32px, 8vh, 96px);
  animation: fade-up 0.6s cubic-bezier(0.22, 1, 0.36, 1) 0.06s both;
}

.stage-kicker {
  display: inline-flex;
  align-items: center;
  gap: 12px;
  margin: 0;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.08em;
  color: var(--brand);
}

.stage-kicker::before {
  content: '';
  width: 30px;
  height: 1px;
  background: currentColor;
  opacity: 0.45;
}

h1 {
  margin: 20px 0 0;
  font-family: var(--font-serif);
  font-size: clamp(38px, 4.2vw, 60px);
  line-height: 1.14;
  font-weight: 700;
  letter-spacing: -0.02em;
  text-wrap: balance;
}

h1 .accent {
  color: var(--accent);
}

.lede {
  max-width: 500px;
  margin: 22px 0 0;
  font-size: 15px;
  line-height: 1.9;
  color: #5f6d66;
}

/* ---------- 食物拼贴 ---------- */

.collage {
  display: flex;
  align-items: flex-start;
  gap: 16px;
  max-width: 640px;
  margin-top: clamp(28px, 5vh, 64px);
  padding-top: 18px;
  animation: fade-up 0.6s cubic-bezier(0.22, 1, 0.36, 1) 0.12s both;
}

.dish {
  margin: 0;
  overflow: hidden;
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.1);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-md);
}

.dish img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.dish-main {
  width: 46%;
  aspect-ratio: 4 / 3;
  transform: rotate(-2deg);
}

.dish-side {
  width: 32%;
  aspect-ratio: 4 / 3;
  transform: rotate(2.5deg) translateY(14px);
}

.dish-drink {
  width: 22%;
  aspect-ratio: 4 / 3;
  transform: rotate(-1.5deg) translateY(-6px);
}

.collage-note {
  position: absolute;
  top: -6px;
  right: 0;
  display: grid;
  gap: 1px;
  padding: 9px 14px;
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.1);
  border-radius: 12px;
  box-shadow: var(--shadow-sm);
  transform: rotate(3deg);
  animation: drift 6s ease-in-out infinite;
}

.collage-note strong {
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.04em;
}

.collage-note span {
  font-size: 10px;
  letter-spacing: 0.08em;
  color: var(--muted);
}

/* ---------- 底部能力点 ---------- */

.stage-points {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 20px;
  max-width: 640px;
  margin-top: auto;
  padding-top: 22px;
  border-top: 1px solid rgba(31, 55, 47, 0.12);
  animation: fade-up 0.6s cubic-bezier(0.22, 1, 0.36, 1) 0.18s both;
}

.stage-points strong {
  display: block;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.03em;
}

.stage-points span {
  display: block;
  margin-top: 5px;
  font-size: 11px;
  color: #5f6d66;
}

/* ---------- 登录侧 ---------- */

.auth-panel {
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 48px clamp(28px, 4.5vw, 72px);
  background: var(--surface-card);
  border-left: 1px solid rgba(21, 77, 64, 0.08);
  box-shadow: -8px 0 32px rgba(21, 77, 64, 0.04);
}

.auth-inner {
  width: min(100%, 380px);
  margin: 0 auto;
  animation: fade-up 0.6s var(--ease-out) 0.1s both;
}

.auth-head h2 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: 30px;
  font-weight: 700;
  letter-spacing: -0.01em;
}

.auth-head p {
  margin: 10px 0 0;
  font-size: 14px;
  color: #5f6d66;
}

.auth-form {
  display: grid;
  gap: 18px;
  margin-top: 34px;
}

.field {
  display: grid;
  gap: 8px;
}

.field-label {
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.04em;
  color: #46564f;
}

:deep(.el-input__wrapper) {
  height: 50px;
  padding: 0 14px;
  background: #f5f2e8;
  border-radius: 12px;
  box-shadow: 0 0 0 1px #e5dfd0 inset;
  transition: background 0.2s ease, box-shadow 0.2s ease;
}

:deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #d3ccba inset;
}

:deep(.el-input__wrapper.is-focus) {
  background: #fffdf8;
  box-shadow: 0 0 0 1px var(--brand) inset, 0 0 0 4px rgba(31, 111, 92, 0.12);
}

:deep(.el-input__inner) {
  font-size: 14px;
  color: var(--ink);
}

:deep(.el-input__inner::placeholder) {
  color: #7d7568;
}

.form-error {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin: 0;
  padding: 10px 12px;
  font-size: 13px;
  line-height: 1.6;
  color: #943c2b;
  background: #fbeee8;
  border: 1px solid #f0d3c7;
  border-radius: 10px;
}

.error-dot {
  flex: 0 0 auto;
  width: 16px;
  height: 16px;
  margin-top: 1px;
  font-size: 11px;
  font-weight: 700;
  line-height: 16px;
  text-align: center;
  color: #fbeee8;
  background: #b44935;
  border-radius: 50%;
}

.submit-button {
  width: 100%;
  height: 50px;
  margin-top: 4px;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.04em;
  border-radius: 12px;
  box-shadow: 0 12px 26px rgba(31, 111, 92, 0.2);
  transition: transform 0.18s ease, box-shadow 0.18s ease, background 0.18s ease;
}

.submit-button:hover {
  transform: translateY(-1px);
  box-shadow: 0 16px 30px rgba(31, 111, 92, 0.24);
}

.submit-button:active {
  transform: translateY(0) scale(0.995);
}

.submit-icon {
  margin-left: 8px;
  transition: transform 0.2s ease;
}

.submit-button:hover .submit-icon {
  transform: translateX(3px);
}

.auth-links {
  display: grid;
  gap: 16px;
  margin-top: 28px;
  padding-top: 22px;
  border-top: 1px solid var(--line);
}

.register-line {
  margin: 0;
  font-size: 13px;
  color: #5f6d66;
}

.text-button {
  padding: 0;
  font: inherit;
  font-weight: 600;
  color: var(--brand);
  background: transparent;
  border: 0;
  cursor: pointer;
}

.text-button:hover {
  text-decoration: underline;
  text-underline-offset: 3px;
}

.guest-link {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  width: fit-content;
  font-size: 13px;
  font-weight: 600;
  color: var(--ink);
}

.guest-link .el-icon {
  color: var(--brand);
  transition: transform 0.2s ease;
}

.guest-link:hover .el-icon {
  transform: translateX(3px);
}

.text-button:focus-visible,
.guest-link:focus-visible {
  outline: 2px solid var(--brand);
  outline-offset: 4px;
  border-radius: 4px;
}

.auth-note {
  margin: 44px 0 0;
  font-size: 11px;
  color: #5f6d66;
}

/* ---------- 注册弹窗内容 ---------- */

.dialog-intro {
  margin: 0 0 18px;
  font-size: 13px;
  color: #5f6d66;
}

.register-form {
  display: grid;
  gap: 14px;
}

/* ---------- 动效 ---------- */

@keyframes fade-up {
  from {
    opacity: 0;
    transform: translateY(14px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

@keyframes drift {
  0%,
  100% {
    transform: rotate(3deg) translateY(0);
  }
  50% {
    transform: rotate(3deg) translateY(-6px);
  }
}

/* ---------- 响应式 ---------- */

@media (max-width: 1080px) {
  .login-page {
    grid-template-columns: minmax(0, 1fr);
  }

  .brand-stage {
    min-height: 0;
    padding-bottom: 36px;
  }

  .stage-copy {
    margin-top: 36px;
  }

  h1 {
    font-size: clamp(36px, 6vw, 52px);
  }

  .collage {
    margin-top: 28px;
  }

  .stage-points {
    margin-top: 32px;
  }

  .auth-panel {
    justify-content: flex-start;
    padding: 40px clamp(24px, 8vw, 96px) 56px;
    border-left: 0;
    border-top: 1px solid #e8e1d2;
  }

  .auth-inner {
    width: min(100%, 460px);
  }

  .auth-note {
    margin-top: 32px;
  }
}

@media (max-width: 640px) {
  .brand-stage {
    padding: 22px 20px 28px;
  }

  .brand-mark {
    width: 36px;
    height: 36px;
  }

  .brand-name strong {
    font-size: 16px;
  }

  .stage-copy {
    margin-top: 28px;
  }

  h1 {
    margin-top: 14px;
    font-size: clamp(30px, 8.4vw, 40px);
  }

  .lede {
    margin-top: 16px;
    font-size: 14px;
    line-height: 1.8;
  }

  .collage {
    gap: 10px;
    margin-top: 22px;
    padding-top: 12px;
  }

  .collage-note {
    display: none;
  }

  .stage-points {
    display: none;
  }

  .auth-panel {
    padding: 32px 20px calc(40px + env(safe-area-inset-bottom));
  }

  .auth-head h2 {
    font-size: 26px;
  }

  .auth-form {
    margin-top: 26px;
  }

  .auth-note {
    margin-top: 28px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .brand-lockup,
  .stage-copy,
  .collage,
  .stage-points,
  .auth-inner,
  .collage-note {
    animation: none;
  }

  .submit-button,
  .submit-icon,
  .guest-link .el-icon {
    transition: none;
  }
}
</style>

<style>
/* 注册弹窗被 teleport 到 body，需在全局作用域内使用命名空间样式 */
.register-modal {
  background-color: rgba(23, 37, 31, 0.38);
  backdrop-filter: blur(3px);
}

.register-dialog.el-dialog {
  padding: 0;
  background: #fbf9f2;
  border: 1px solid var(--line);
  border-radius: 18px;
  box-shadow: 0 24px 64px rgba(31, 55, 47, 0.18);
}

.register-dialog .el-dialog__header {
  padding: 26px 28px 0;
  margin: 0;
}

.register-dialog .el-dialog__title {
  font-size: 20px;
  font-weight: 700;
  letter-spacing: -0.01em;
  color: var(--ink);
}

.register-dialog .el-dialog__headerbtn {
  top: 18px;
  right: 18px;
}

.register-dialog .el-dialog__body {
  padding: 18px 28px 4px;
}

.register-dialog .el-dialog__footer {
  padding: 16px 28px 24px;
}

.register-dialog .el-input__wrapper {
  height: 46px;
  padding: 0 14px;
  background: #f5f2e8;
  border-radius: 12px;
  box-shadow: 0 0 0 1px #e5dfd0 inset;
  transition: background 0.2s ease, box-shadow 0.2s ease;
}

.register-dialog .el-input__wrapper:hover {
  box-shadow: 0 0 0 1px #d3ccba inset;
}

.register-dialog .el-input__wrapper.is-focus {
  background: #fffdf8;
  box-shadow: 0 0 0 1px var(--brand) inset, 0 0 0 4px rgba(31, 111, 92, 0.12);
}

.register-dialog .el-dialog__footer .el-button:not(.el-button--primary) {
  color: var(--muted);
  background: transparent;
  border-color: transparent;
}

.register-dialog .el-dialog__footer .el-button:not(.el-button--primary):hover {
  color: var(--ink);
  background: #efeadd;
  border-color: transparent;
}

.register-dialog .field {
  display: grid;
  gap: 7px;
}

.register-dialog .field-label {
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.04em;
  color: #46564f;
}

.register-dialog .form-error {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin: 0;
  padding: 10px 12px;
  font-size: 13px;
  line-height: 1.6;
  color: #943c2b;
  background: #fbeee8;
  border: 1px solid #f0d3c7;
  border-radius: 10px;
}

.register-dialog .error-dot {
  flex: 0 0 auto;
  width: 16px;
  height: 16px;
  margin-top: 1px;
  font-size: 11px;
  font-weight: 700;
  line-height: 16px;
  text-align: center;
  color: #fbeee8;
  background: #b44935;
  border-radius: 50%;
}
</style>
