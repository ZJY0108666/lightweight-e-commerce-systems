<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import {
  createAdminShop,
  fetchAdminShops,
  updateAdminShop,
  updateAdminShopStatus,
} from '../../api/admin'
import type { AdminShop } from '../../types'

const keyword = ref('')
const status = ref('')
const page = ref(1)
const total = ref(0)
const shops = ref<AdminShop[]>([])
const loading = ref(false)
const PAGE_SIZE = 10

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const form = reactive({
  name: '',
  intro: '',
  contact: '',
  returnAddress: '',
})

onMounted(load)

async function load() {
  loading.value = true
  try {
    const result = await fetchAdminShops({
      keyword: keyword.value.trim(),
      status: status.value,
      page: page.value,
      size: PAGE_SIZE,
    })
    shops.value = result.items
    total.value = result.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '店铺加载失败')
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

function openCreate() {
  editingId.value = null
  form.name = ''
  form.intro = ''
  form.contact = ''
  form.returnAddress = ''
  dialogVisible.value = true
}

function openEdit(shop: AdminShop) {
  editingId.value = shop.id
  form.name = shop.name
  form.intro = shop.intro ?? ''
  form.contact = shop.contact ?? ''
  form.returnAddress = shop.returnAddress ?? ''
  dialogVisible.value = true
}

async function submit() {
  if (!form.name.trim()) {
    ElMessage.warning('店铺名称不能为空')
    return
  }
  saving.value = true
  try {
    const payload = {
      name: form.name.trim(),
      intro: form.intro.trim() || undefined,
      contact: form.contact.trim() || undefined,
      returnAddress: form.returnAddress.trim() || undefined,
    }
    if (editingId.value === null) {
      await createAdminShop(payload)
      ElMessage.success('店铺已创建')
      page.value = 1
    } else {
      await updateAdminShop(editingId.value, payload)
      ElMessage.success('店铺已更新')
    }
    dialogVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '保存失败')
  } finally {
    saving.value = false
  }
}

async function toggleStatus(shop: AdminShop) {
  try {
    if (shop.status === 'ACTIVE') {
      const { value } = await ElMessageBox.prompt(
        '停用后公开页隐藏、商家后台不可操作；存在未完成订单/售后/订阅时会被拒绝。',
        `停用「${shop.name}」`,
        {
          inputPlaceholder: '停用原因（必填）',
          inputValidator: (value: string) =>
            value && value.trim() ? true : '请填写停用原因',
          confirmButtonText: '确认停用',
          cancelButtonText: '取消',
        },
      )
      await updateAdminShopStatus(shop.id, 'DISABLED', value?.trim() || undefined)
      ElMessage.success('店铺已停用')
    } else {
      await ElMessageBox.confirm(`确认启用「${shop.name}」？`, '启用店铺', {
        type: 'info',
        confirmButtonText: '确认启用',
        cancelButtonText: '取消',
      })
      await updateAdminShopStatus(shop.id, 'ACTIVE', '管理员启用')
      ElMessage.success('店铺已启用')
    }
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error instanceof Error ? error.message : '状态更新失败')
    }
  }
}
</script>

<template>
  <div class="shops-page">
    <header class="page-heading">
      <div>
        <p class="eyebrow">STORE DIRECTORY</p>
        <h1>店铺管理</h1>
        <p class="heading-sub">维护平台店铺，绑定商家账号，控制营业状态。</p>
      </div>
      <el-button type="primary" @click="openCreate">
        <el-icon><Plus /></el-icon>
        新建店铺
      </el-button>
    </header>

    <div class="toolbar">
      <div class="filters">
        <el-input
          v-model="keyword"
          placeholder="搜索店铺名称或简介"
          clearable
          style="width: 240px"
          @keyup.enter="search"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-select v-model="status" placeholder="全部状态" clearable style="width: 130px" @change="search">
          <el-option label="营业中" value="ACTIVE" />
          <el-option label="已停用" value="DISABLED" />
        </el-select>
        <el-button plain @click="search">查询</el-button>
      </div>
      <el-button text :loading="loading" @click="load">
        <el-icon><Refresh /></el-icon>
        刷新
      </el-button>
    </div>

    <section class="panel" v-loading="loading">
      <el-empty v-if="!loading && shops.length === 0" description="暂无店铺" />
      <el-table v-else :data="shops" row-key="id">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="店铺" min-width="210">
          <template #default="{ row }">
            <div class="shop-cell">
              <strong>{{ row.name }}</strong>
              <span>{{ row.intro || '—' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'danger'" effect="plain">
              {{ row.statusLabel }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="merchantCount" label="商家数" width="90" />
        <el-table-column prop="productCount" label="商品数" width="90" />
        <el-table-column prop="contact" label="联系方式" min-width="150" show-overflow-tooltip />
        <el-table-column label="状态原因" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.statusReason || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <el-button text size="small" @click="openEdit(row as AdminShop)">编辑</el-button>
            <el-button
              text
              size="small"
              :type="row.status === 'ACTIVE' ? 'danger' : 'primary'"
              @click="toggleStatus(row as AdminShop)"
            >
              {{ row.status === 'ACTIVE' ? '停用' : '启用' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="page"
          :page-size="PAGE_SIZE"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="load"
        />
      </div>
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId === null ? '新建店铺' : '编辑店铺'"
      width="520px"
      destroy-on-close
    >
      <el-form label-position="top">
        <el-form-item label="店铺名称">
          <el-input v-model="form.name" maxlength="80" />
        </el-form-item>
        <el-form-item label="店铺简介">
          <el-input v-model="form.intro" type="textarea" :rows="3" maxlength="300" show-word-limit />
        </el-form-item>
        <el-form-item label="联系方式">
          <el-input v-model="form.contact" maxlength="100" />
        </el-form-item>
        <el-form-item label="退货地址">
          <el-input v-model="form.returnAddress" maxlength="300" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.shops-page {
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

.eyebrow {
  margin: 0 0 8px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.18em;
  color: var(--accent);
}

.page-heading h1 {
  margin: 0;
  font-size: clamp(28px, 4vw, 40px);
  letter-spacing: -0.03em;
}

.heading-sub {
  margin: 10px 0 0;
  font-size: 13px;
  color: var(--muted);
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.panel {
  padding: 18px;
  background: rgba(255, 255, 255, 0.62);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.shop-cell {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.shop-cell span {
  overflow: hidden;
  font-size: 11px;
  color: var(--muted);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}

@media (max-width: 640px) {
  .page-heading,
  .toolbar {
    align-items: flex-start;
    flex-direction: column;
  }
}
</style>
