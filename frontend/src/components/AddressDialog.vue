<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import type { Address, AddressPayload } from '../types'
import { createAddress, updateAddress } from '../api/address'

const props = defineProps<{
  modelValue: boolean
  address?: Address | null
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  saved: []
}>()

const form = reactive<AddressPayload>({
  receiver: '',
  phone: '',
  addressLine: '',
  isDefault: false,
})
const saving = ref(false)
const isCurrentDefault = computed(() => !!props.address?.isDefault)

function fillForm() {
  form.receiver = props.address?.receiver ?? ''
  form.phone = props.address?.phone ?? ''
  form.addressLine = props.address?.addressLine ?? ''
  form.isDefault = props.address?.isDefault ?? false
}

watch(
  () => props.modelValue,
  (open) => {
    if (open) fillForm()
  },
)

watch(
  () => props.address,
  () => {
    if (props.modelValue) fillForm()
  },
)

async function save() {
  if (!form.receiver.trim() || !form.phone.trim() || !form.addressLine.trim()) {
    ElMessage.warning('请填写收货人、手机号和详细地址')
    return
  }
  saving.value = true
  try {
    const payload: AddressPayload = {
      receiver: form.receiver.trim(),
      phone: form.phone.trim(),
      addressLine: form.addressLine.trim(),
      isDefault: form.isDefault,
    }
    if (props.address) {
      await updateAddress(props.address.id, payload)
    } else {
      await createAddress(payload)
    }
    ElMessage.success('收货地址已保存')
    emit('saved')
    emit('update:modelValue', false)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '保存失败')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    :title="address ? '编辑收货地址' : '新增收货地址'"
    width="480px"
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <el-form label-position="top" class="address-form">
      <el-form-item label="收货人">
        <el-input v-model="form.receiver" placeholder="请输入收货人姓名" maxlength="30" />
      </el-form-item>
      <el-form-item label="手机号">
        <el-input v-model="form.phone" placeholder="请输入手机号" maxlength="20" />
      </el-form-item>
      <el-form-item label="详细地址">
        <el-input
          v-model="form.addressLine"
          type="textarea"
          :rows="3"
          placeholder="省 / 市 / 区 / 街道 / 门牌号"
          maxlength="300"
          show-word-limit
        />
      </el-form-item>
      <el-checkbox v-model="form.isDefault" :disabled="isCurrentDefault">设为默认地址</el-checkbox>
      <p v-if="isCurrentDefault" class="default-hint">
        当前地址已是默认地址；如需切换，请把其他地址设为默认。
      </p>
    </el-form>

    <template #footer>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
      <el-button type="primary" :loading="saving" @click="save">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.address-form :deep(.el-form-item) {
  margin-bottom: 18px;
}

.address-form :deep(.el-checkbox) {
  margin-top: -2px;
}

.default-hint {
  margin: 4px 0 0;
  font-size: 11px;
  color: var(--muted);
}
</style>
