<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { changePassword } from '../api/profile'
import { useAuthStore } from '../stores/auth'
import { passwordError } from '../utils/password'

const props = defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{ 'update:modelValue': [value: boolean] }>()
const router = useRouter()
const auth = useAuthStore()

const form = reactive({
  oldPassword: '',
  newPassword: '',
  confirm: '',
})
const submitting = ref(false)

watch(
  () => props.modelValue,
  (visible) => {
    if (visible) {
      form.oldPassword = ''
      form.newPassword = ''
      form.confirm = ''
    }
  },
)

function close() {
  emit('update:modelValue', false)
}

async function submit() {
  if (!form.oldPassword || !form.newPassword) {
    ElMessage.warning('请填写旧密码和新密码')
    return
  }
  const pwdError = passwordError(form.newPassword)
  if (pwdError) {
    ElMessage.warning(pwdError)
    return
  }
  if (form.oldPassword === form.newPassword) {
    ElMessage.warning('新密码不能与旧密码相同')
    return
  }
  if (form.newPassword !== form.confirm) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }

  submitting.value = true
  try {
    await changePassword(form.oldPassword, form.newPassword)
    ElMessage.success('密码已修改，请使用新密码重新登录')
    close()
    await auth.logout()
    await router.replace({ name: 'login' })
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '修改密码失败')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    title="修改密码"
    width="440px"
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <el-form label-position="top" @submit.prevent>
      <el-form-item label="旧密码">
        <el-input
          v-model="form.oldPassword"
          type="password"
          show-password
          autocomplete="current-password"
        />
      </el-form-item>
      <el-form-item label="新密码">
        <el-input
          v-model="form.newPassword"
          type="password"
          show-password
          autocomplete="new-password"
          placeholder="8—30 位，含字母和数字"
        />
      </el-form-item>
      <el-form-item label="确认新密码">
        <el-input
          v-model="form.confirm"
          type="password"
          show-password
          autocomplete="new-password"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="submit">确认修改</el-button>
    </template>
  </el-dialog>
</template>
