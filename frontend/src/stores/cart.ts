import { ref } from 'vue'
import { defineStore } from 'pinia'
import { fetchCartCount } from '../api/cart'
import { useAuthStore } from './auth'

export const useCartStore = defineStore('cart', () => {
  const count = ref(0)
  const drawerOpen = ref(false)
  const bumpSeq = ref(0)

  async function refresh(): Promise<void> {
    const auth = useAuthStore()
    if (!auth.user || auth.user.role !== 'CONSUMER') {
      count.value = 0
      return
    }
    try {
      count.value = await fetchCartCount()
    } catch {
      count.value = 0
    }
  }

  function openDrawer(): void {
    drawerOpen.value = true
  }

  function closeDrawer(): void {
    drawerOpen.value = false
  }

  async function notifyAdded(): Promise<void> {
    bumpSeq.value += 1
    await refresh()
  }

  function clear(): void {
    count.value = 0
    drawerOpen.value = false
  }

  return { count, drawerOpen, bumpSeq, refresh, openDrawer, closeDrawer, notifyAdded, clear }
})
