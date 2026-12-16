import { ref } from 'vue'
import { defineStore } from 'pinia'
import { fetchHealthProfile } from '../api/health'
import type { HealthProfile } from '../types'
import { useAuthStore } from './auth'

export const useHealthStore = defineStore('health', () => {
  const profile = ref<HealthProfile | null>(null)
  const loaded = ref(false)
  const loading = ref(false)

  async function ensureLoaded(): Promise<HealthProfile | null> {
    const auth = useAuthStore()
    if (!auth.user || auth.user.role !== 'CONSUMER') {
      clear()
      return null
    }
    if (loaded.value || loading.value) {
      return profile.value
    }
    loading.value = true
    try {
      profile.value = await fetchHealthProfile()
      loaded.value = true
    } catch {
      profile.value = null
      loaded.value = true
    } finally {
      loading.value = false
    }
    return profile.value
  }

  function sync(next: HealthProfile | null): void {
    profile.value = next
    loaded.value = true
  }

  function clear(): void {
    profile.value = null
    loaded.value = false
  }

  return { profile, loaded, loading, ensureLoaded, sync, clear }
})
