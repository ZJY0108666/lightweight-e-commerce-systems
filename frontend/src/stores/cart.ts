import { ref } from 'vue'
import { defineStore } from 'pinia'
import { fetchCartCount } from '../api/cart'
import { useAuthStore } from './auth'

export const useCartStore = defineStore('cart', () => {
  const count = ref(0)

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

  function clear(): void {
    count.value = 0
  }

  return { count, refresh, clear }
})
