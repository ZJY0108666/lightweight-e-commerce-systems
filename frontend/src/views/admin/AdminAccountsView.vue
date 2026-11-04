<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import {
  createMerchantAccount,
  fetchAdminAccounts,
  fetchAdminShops,
  resetAdminUserPassword,
  updateAdminUserStatus,
} from '../../api/admin'
import type { AdminShop, AdminUser } from '../../types'
import { formatDateTime } from '../../utils/format'
import { passwordError } from '../../utils/password'

type RoleTab = 'CONSUMER' | 'MERCHANT'

const role = ref<RoleTab>('CONSUMER')
const keyword = ref('')
const status = ref('')
const page = ref(1)
const total = ref(0)
const users = ref<AdminUser[]>([])
const loading = ref(false)
const PAGE_SIZE = 10

const statusDialogVisible = ref(false)
const updating = ref(false)
const currentUser = ref<AdminUser | null>(null)
const statusForm = reactive({
  status: 'DISABLED' as 'ACTIVE' | 'DISABLED',
  reason: '',
})

const resetDialogVisible = ref(false)
const resetting = ref(false)
const resetTarget = ref<AdminUser | null>(null)
const resetForm = reactive({ newPassword: '', confirm: '' })

const createDialogVisible = ref(false)
const creating = ref(false)
const shops = ref<AdminShop[]>([])
const shopsLoading = ref(false)
const createForm = reactive({
  username: '',
  password: '',
  nickname: '',
  phone: '',
  shopId: null as number | null,
})

onMounted(load)

watch(role, () => {
  page.value = 1
  users.value = []
  load()
})

watch(status, () => {
  page.value = 1
  load()
})

async function load() {
  loading.value = true
  try {
    const result = await fetchAdminAccounts({
      role: role.value,
      keyword: keyword.value.trim(),
      status: status.value,
      page: page.value,
      size: PAGE_SIZE,
    })
    users.value = result.items
    total.value = result.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '账号加载失败')
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

function changePage(next: number) {
  page.value = next
  load()
}

function openStatusDialog(user: AdminUser) {
  currentUser.value = user
  statusForm.status = user.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
  statusForm.reason = ''
  statusDialogVisible.value = true
}

async function submitStatus() {
  if (!currentUser.value) return
  if (!statusForm.reason.trim()) {
    ElMessage.warning('请填写操作原因')
    return
  }
  updating.value = true
  try {
    await updateAdminUserStatus(currentUser.value.id, statusForm.status, statusForm.reason.trim())
    ElMessage.success(statusForm.status === 'DISABLED' ? '账号已禁用' : '账号已恢复')
    statusDialogVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '操作失败')
  } finally {
    updating.value = false
  }
}

function openResetDialog(user: AdminUser) {
  resetTarget.value = user
  resetForm.newPassword = ''
  resetForm.confirm = ''
  resetDialogVisible.value = true
}

async function submitReset() {
  if (!resetTarget.value) return
  if (!resetForm.newPassword) {
    ElMessage.warning('请填写新密码')
    return
  }
  const pwdError = passwordError(resetForm.newPassword)
  if (pwdError) {
    ElMessage.warning(pwdError)
    return
  }
  if (resetForm.newPassword !== resetForm.confirm) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  resetting.value = true
  try {
    await resetAdminUserPassword(resetTarget.value.id, resetForm.newPassword)
    ElMessage.success('密码已重置，旧会话已失效；请通知用户使用新密码登录')
    resetDialogVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '重置密码失败')
  } finally {
    resetting.value = false
  }
}

async function openCreateMerchant() {
  createForm.username = ''
  createForm.password = ''
  createForm.nickname = ''
  createForm.phone = ''
  createForm.shopId = null
  createDialogVisible.value = true
  shopsLoading.value = true
  try {
    const result = await fetchAdminShops({ status: 'ACTIVE', page: 1, size: 50 })
    shops.value = result.items
    if (shops.value.length === 1) {
      createForm.shopId = shops.value[0].id
    }
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '店铺加载失败')
  } finally {
    shopsLoading.value = false
  }
}

async function submitCreateMerchant() {
  if (!createForm.username.trim() || !createForm.password || !createForm.nickname.trim()) {
    ElMessage.warning('用户名、密码和昵称不能为空')
    return
  }
  if (!createForm.shopId) {
    ElMessage.warning('请选择要绑定的店铺')
    return
  }
  const pwdError = passwordError(createForm.password)
  if (pwdError) {
    ElMessage.warning(pwdError)
    return
  }
  creating.value = true
  try {
    await createMerchantAccount({
      username: createForm.username.trim(),
      password: createForm.password,
      nickname: createForm.nickname.trim(),
      phone: createForm.phone.trim() || undefined,
      shopId: createForm.shopId,
    })
    ElMessage.success('商家账号已创建')
    createDialogVisible.value = false
    role.value = 'MERCHANT'
    status.value = ''
    page.value = 1
    await load()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '创建失败')
  } finally {
    creating.value = false
  }
}
</script>

<template>
  <div class="accounts-page">
    <header class="page-heading">
      <div>
        <p class="eyebrow">ACCOUNT GOVERNANCE</p>
        <h1>账号管理</h1>
        <p class="heading-sub">管理消费者与商家账号状态；管理员账号不在治理范围，禁用后立即失效。</p>
      </div>
      <el-button v-if="role === 'MERCHANT'" type="primary" @click="openCreateMerchant">
        <el-icon><Plus /></el-icon>
        新增商家
      </el-button>
    </header>

    <div class="role-tabs">
      <button
        type="button"
        class="role-chip"
        :class="{ active: role === 'CONSUMER' }"
        @click="role = 'CONSUMER'"
      >
        消费者账号
      </button>
      <button
        type="button"
        class="role-chip"
        :class="{ active: role === 'MERCHANT' }"
        @click="role = 'MERCHANT'"
      >
        商家账号
      </button>
    </div>

    <div class="toolbar">
      <div class="filter-row">
        <el-input
          v-model="keyword"
          :placeholder="role === 'CONSUMER' ? '搜索用户名或昵称' : '搜索商家用户名或昵称'"
          clearable
          @keyup.enter="search"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-select v-model="status" placeholder="全部状态" style="width: 140px">
          <el-option label="全部状态" value="" />
          <el-option label="正常" value="ACTIVE" />
          <el-option label="已禁用" value="DISABLED" />
        </el-select>
        <el-button plain @click="search">查询</el-button>
      </div>
      <el-button text :loading="loading" @click="load">
        <el-icon><Refresh /></el-icon>
        刷新
      </el-button>
    </div>

    <section class="panel" v-loading="loading">
      <el-empty v-if="!loading && users.length === 0" :description="`暂无${role === 'CONSUMER' ? '消费者' : '商家'}账号`" />
      <el-table v-else :data="users" row-key="id">
        <el-table-column label="账号" min-width="180">
          <template #default="{ row }">
            <div class="account-cell">
              <strong>{{ row.username }}</strong>
              <span>{{ row.nickname || '—' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="phoneMasked" label="手机号" width="130" />
        <el-table-column prop="roleLabel" label="角色" width="90" />
        <el-table-column label="店铺" width="140">
          <template #default="{ row }">{{ row.shopName || '—' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'danger'" effect="plain">
              {{ row.statusLabel }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态原因" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.statusReason || '—' }}</template>
        </el-table-column>
        <el-table-column label="注册时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button text size="small" @click="openResetDialog(row as AdminUser)">重置密码</el-button>
            <el-button
              text
              size="small"
              :type="row.status === 'ACTIVE' ? 'danger' : 'primary'"
              @click="openStatusDialog(row as AdminUser)"
            >
              {{ row.status === 'ACTIVE' ? '禁用账号' : '恢复账号' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>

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
    </section>

    <el-dialog v-model="statusDialogVisible" title="变更账号状态" width="440px" destroy-on-close>
      <div v-if="currentUser" class="dialog-summary">
        <span>账号</span>
        <strong>{{ currentUser.username }}（{{ currentUser.nickname }}）</strong>
        <span>目标状态</span>
        <strong>{{ statusForm.status === 'DISABLED' ? '禁用' : '恢复为正常' }}</strong>
      </div>
      <el-form label-position="top">
        <el-form-item label="操作原因（必填，写入操作日志）">
          <el-input
            v-model="statusForm.reason"
            type="textarea"
            :rows="3"
            maxlength="200"
            show-word-limit
            placeholder="例如：违规刷单、账号申诉通过"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="statusDialogVisible = false">取消</el-button>
        <el-button
          :type="statusForm.status === 'DISABLED' ? 'danger' : 'primary'"
          :loading="updating"
          @click="submitStatus"
        >
          确认{{ statusForm.status === 'DISABLED' ? '禁用' : '恢复' }}
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="resetDialogVisible" title="重置账号密码" width="440px" destroy-on-close>
      <div v-if="resetTarget" class="dialog-summary">
        <span>账号</span>
        <strong>{{ resetTarget.username }}（{{ resetTarget.nickname }}）</strong>
        <span>角色</span>
        <strong>{{ resetTarget.roleLabel }}</strong>
      </div>
      <el-form label-position="top">
        <el-form-item label="新密码（8—30 位，含字母和数字）">
          <el-input
            v-model="resetForm.newPassword"
            type="password"
            show-password
            autocomplete="new-password"
          />
        </el-form-item>
        <el-form-item label="确认新密码">
          <el-input
            v-model="resetForm.confirm"
            type="password"
            show-password
            autocomplete="new-password"
          />
        </el-form-item>
      </el-form>
      <el-alert
        type="warning"
        show-icon
        :closable="false"
        title="重置后请通知用户使用新密码登录；本次操作会写入操作日志。"
      />
      <template #footer>
        <el-button @click="resetDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="resetting" @click="submitReset">确认重置</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="createDialogVisible" title="新增商家账号" width="460px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="用户名（4—20 位字母/数字/下划线）">
          <el-input v-model="createForm.username" maxlength="20" />
        </el-form-item>
        <el-form-item label="初始密码（8—30 位，含字母和数字）">
          <el-input v-model="createForm.password" type="password" show-password maxlength="30" />
        </el-form-item>
        <el-form-item label="昵称">
          <el-input v-model="createForm.nickname" maxlength="30" />
        </el-form-item>
        <el-form-item label="手机号（可选）">
          <el-input v-model="createForm.phone" maxlength="20" />
        </el-form-item>
        <el-form-item label="绑定店铺（必选）">
          <el-select
            v-model="createForm.shopId"
            :loading="shopsLoading"
            placeholder="请选择店铺"
            style="width: 100%"
          >
            <el-option
              v-for="shop in shops"
              :key="shop.id"
              :label="shop.name"
              :value="shop.id"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <el-alert
        type="info"
        show-icon
        :closable="false"
        title="新商家账号只能绑定一个店铺；一个店铺可以有多个商家账号。"
      />
      <template #footer>
        <el-button @click="createDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="submitCreateMerchant">创建账号</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.accounts-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.page-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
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

.role-tabs {
  display: flex;
  gap: 8px;
  padding: 14px 0;
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}

.role-chip {
  padding: 8px 16px;
  font: inherit;
  font-size: 12px;
  color: var(--muted);
  background: transparent;
  border: 1px solid var(--line);
  border-radius: 999px;
  cursor: pointer;
}

.role-chip:hover,
.role-chip.active {
  color: #f6f1e6;
  background: var(--brand);
  border-color: var(--brand);
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
}

.filter-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.filter-row .el-input {
  width: 240px;
}

.panel {
  padding: 18px;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.account-cell {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.account-cell strong {
  font-size: 13px;
}

.account-cell span {
  font-size: 11px;
  color: var(--muted);
}

.pagination {
  display: flex;
  justify-content: center;
  padding-top: 16px;
}

.dialog-summary {
  display: grid;
  grid-template-columns: auto 1fr;
  gap: 8px 14px;
  margin-bottom: 16px;
  padding: 12px;
  font-size: 11px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 10px;
}

.dialog-summary span {
  color: var(--muted);
}

@media (max-width: 680px) {
  .page-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .filter-row {
    width: 100%;
  }

  .filter-row .el-input {
    flex: 1;
    width: auto;
  }
}
</style>
