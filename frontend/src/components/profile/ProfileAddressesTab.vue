<script setup lang="ts">
import { ref } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AddressDialog from '../AddressDialog.vue'
import { deleteAddress as removeAddressApi, setDefaultAddress } from '../../api/address'
import type { Address } from '../../types'

defineProps<{
  addresses: Address[]
}>()

const emit = defineEmits<{
  reload: []
}>()

const addressDialogVisible = ref(false)
const editingAddress = ref<Address | null>(null)

function openNewAddress() {
  editingAddress.value = null
  addressDialogVisible.value = true
}

function openEditAddress(address: Address) {
  editingAddress.value = address
  addressDialogVisible.value = true
}

async function removeAddress(address: Address) {
  try {
    await ElMessageBox.confirm(`确定删除「${address.addressLine}」吗？`, '删除地址', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '保留',
    })
    await removeAddressApi(address.id)
    ElMessage.success('地址已删除')
    emit('reload')
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error instanceof Error ? error.message : '删除失败')
    }
  }
}

async function makeDefault(address: Address) {
  try {
    await setDefaultAddress(address.id)
    ElMessage.success('已设为默认地址')
    emit('reload')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '设置失败')
  }
}
</script>

<template>
  <section class="panel">
    <div class="panel-heading">
      <div>
        <p class="eyebrow">ADDRESSES</p>
        <h2>收货地址</h2>
      </div>
      <el-button type="primary" plain @click="openNewAddress">
        <el-icon><Plus /></el-icon>
        新增地址
      </el-button>
    </div>

    <el-empty v-if="addresses.length === 0" description="还没有收货地址">
      <el-button type="primary" plain @click="openNewAddress">新增地址</el-button>
    </el-empty>

    <div v-else class="address-grid">
      <article v-for="address in addresses" :key="address.id" class="address-card">
        <div class="address-top">
          <strong>{{ address.receiver }}</strong>
          <span>{{ address.phone }}</span>
          <el-tag v-if="address.isDefault" size="small" effect="plain">默认</el-tag>
        </div>
        <p>{{ address.addressLine }}</p>
        <div class="address-actions">
          <el-button v-if="!address.isDefault" text size="small" @click="makeDefault(address)">
            设为默认
          </el-button>
          <el-button text size="small" @click="openEditAddress(address)">编辑</el-button>
          <el-button text size="small" type="danger" @click="removeAddress(address)">删除</el-button>
        </div>
      </article>
    </div>

    <AddressDialog
      v-model="addressDialogVisible"
      :address="editingAddress"
      @saved="emit('reload')"
    />
  </section>
</template>

<style scoped>
.panel {
  padding: 26px;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.eyebrow {
  margin: 0 0 9px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.panel-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 20px;
}

.panel-heading h2 {
  margin: 0;
  font-size: 20px;
}

.address-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.address-card {
  padding: 16px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 12px;
}

.address-top {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 13px;
}

.address-top span {
  font-size: 12px;
  color: var(--muted);
}

.address-card p {
  min-height: 38px;
  margin: 10px 0 12px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--muted);
}

.address-actions {
  display: flex;
  justify-content: flex-end;
  gap: 2px;
  border-top: 1px solid var(--line);
  padding-top: 8px;
}

@media (max-width: 900px) {
  .address-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 560px) {
  .address-grid {
    grid-template-columns: 1fr;
  }
}
</style>
