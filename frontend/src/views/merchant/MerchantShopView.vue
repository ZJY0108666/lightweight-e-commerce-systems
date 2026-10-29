<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Shop } from '@element-plus/icons-vue'
import { fetchMerchantShop, updateMerchantShop } from '../../api/merchantCatalog'

const loading = ref(false)
const saving = ref(false)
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
    const shop = await fetchMerchantShop()
    form.name = shop.name
    form.intro = shop.intro ?? ''
    form.contact = shop.contact ?? ''
    form.returnAddress = shop.returnAddress ?? ''
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '店铺信息加载失败')
  } finally {
    loading.value = false
  }
}

async function save() {
  if (!form.name.trim()) {
    ElMessage.warning('店铺名称不能为空')
    return
  }
  saving.value = true
  try {
    await updateMerchantShop({
      name: form.name.trim(),
      intro: form.intro.trim(),
      contact: form.contact.trim(),
      returnAddress: form.returnAddress.trim(),
    })
    ElMessage.success('店铺信息已保存，前台展示同步更新')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '保存失败')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="shop-settings" v-loading="loading">
    <header class="page-heading">
      <div>
        <p class="eyebrow">STORE PROFILE</p>
        <h1>店铺设置</h1>
        <p class="heading-sub">维护店铺名称、简介与退货地址；修改后消费者前台立即生效。</p>
      </div>
    </header>

    <section class="panel">
      <div class="panel-head">
        <el-icon :size="22"><Shop /></el-icon>
        <div>
          <h2>店铺信息</h2>
          <p>退货地址用于退货退款/换货的售后指引，不会展示在商品页。</p>
        </div>
      </div>

      <el-form label-position="top" class="shop-form">
        <el-form-item label="店铺名称">
          <el-input v-model="form.name" maxlength="80" show-word-limit />
        </el-form-item>
        <el-form-item label="店铺简介">
          <el-input v-model="form.intro" type="textarea" :rows="3" maxlength="300" show-word-limit />
        </el-form-item>
        <el-form-item label="联系方式 / 营业时间">
          <el-input v-model="form.contact" maxlength="100" />
        </el-form-item>
        <el-form-item label="退货地址">
          <el-input v-model="form.returnAddress" maxlength="300" />
        </el-form-item>
      </el-form>

      <div class="form-actions">
        <el-button type="primary" :loading="saving" @click="save">保存店铺信息</el-button>
        <el-button :disabled="loading" @click="load">重新读取</el-button>
      </div>
    </section>
  </div>
</template>

<style scoped>
.shop-settings {
  display: flex;
  flex-direction: column;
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

.panel {
  max-width: 760px;
  padding: 26px;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.panel-head {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding-bottom: 20px;
  color: var(--brand);
  border-bottom: 1px solid var(--line);
}

.panel-head h2 {
  margin: 0;
  font-size: 20px;
  color: var(--ink);
}

.panel-head p {
  margin: 6px 0 0;
  font-size: 11px;
  color: var(--muted);
}

.shop-form {
  margin-top: 22px;
}

.form-actions {
  display: flex;
  gap: 10px;
  margin-top: 6px;
}
</style>
