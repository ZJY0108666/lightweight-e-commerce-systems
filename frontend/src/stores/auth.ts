import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { loginApi, logoutApi, meApi } from '../api/auth'
import type { AuthUser } from '../types'
import { homeFor } from '../utils/role'

export const useAuthStore = defineStore('auth', () => {
  const user = ref<AuthUser | null>(null)
  const initialized = ref(false)
  const loading = ref(false)

  const homePath = computed(() => (user.value ? homeFor(user.value.role) : '/login'))

  async function restore(): Promise<void> {
    if (initialized.value) return
    try {
      user.value = await meApi()
    } catch {
      user.value = null
    } finally {
      initialized.value = true
    }
  }

  async function login(username: string, password: string): Promise<AuthUser> {
    loading.value = true
    try {
      const loggedIn = await loginApi(username, password)
      user.value = loggedIn
      initialized.value = true
      return loggedIn
    } finally {
      loading.value = false
    }
  }

  async function logout(): Promise<void> {
    try {
      await logoutApi()
    } finally {
      user.value = null
      initialized.value = true
    }
  }

  return { user, initialized, loading, homePath, restore, login, logout }
})
