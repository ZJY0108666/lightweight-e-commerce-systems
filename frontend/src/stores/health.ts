import { ref } from 'vue'
import { defineStore } from 'pinia'
import { fetchHealthProfile } from '../api/health'
import type { HealthProfile } from '../types'
import { useAuthStore } from './auth'

export const useHealthStore = defineStore('health', () => {
  const profile = ref<HealthProfile | null>(null)
  const loaded = ref(false)
  const loadedUserId = ref<number | null>(null)
  const loading = ref(false)

  async function ensureLoaded(): Promise<HealthProfile | null> {
    const auth = useAuthStore()
    if (!auth.user || auth.user.role !== 'CONSUMER') {
      clear()
      return null
    }
    const currentUserId = auth.user.id
    if (loaded.value && loadedUserId.value === currentUserId) {
      return profile.value
    }
    if (loadedUserId.value !== currentUserId) {
      profile.value = null
      loaded.value = false
    }
    if (loading.value) {
      return profile.value
    }
    loading.value = true
    try {
      profile.value = await fetchHealthProfile()
      loaded.value = true
      loadedUserId.value = currentUserId
    } catch {
      profile.value = null
      loaded.value = true
      loadedUserId.value = currentUserId
    } finally {
      loading.value = false
    }
    return profile.value
  }

  function sync(next: HealthProfile | null): void {
    const auth = useAuthStore()
    profile.value = next
    loaded.value = true
    loadedUserId.value = auth.user?.id ?? null
  }

  function clear(): void {
    profile.value = null
    loaded.value = false
    loadedUserId.value = null
  }

  return { profile, loaded, loadedUserId, loading, ensureLoaded, sync, clear }
})
