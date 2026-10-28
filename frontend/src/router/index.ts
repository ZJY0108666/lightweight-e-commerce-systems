import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'
import type { Role } from '../types'
import { useAuthStore } from '../stores/auth'
import { homeFor } from '../utils/role'

declare module 'vue-router' {
  interface RouteMeta {
    public?: boolean
    roles?: Role[]
  }
}

const routes: RouteRecordRaw[] = [
  { path: '/', redirect: '/login' },
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue'),
    meta: { public: true },
  },
  {
    path: '/shop',
    name: 'consumer-home',
    component: () => import('../views/ConsumerHomeView.vue'),
    meta: { roles: ['CONSUMER'] },
  },
  {
    path: '/merchant',
    name: 'merchant-home',
    component: () => import('../views/MerchantHomeView.vue'),
    meta: { roles: ['MERCHANT'] },
  },
  {
    path: '/admin',
    name: 'admin-home',
    component: () => import('../views/AdminHomeView.vue'),
    meta: { roles: ['ADMIN'] },
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('../views/NotFoundView.vue'),
    meta: { public: true },
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()

  if (!auth.initialized) {
    await auth.restore()
  }

  if (to.meta.public) {
    if (to.name === 'login' && auth.user) {
      return homeFor(auth.user.role)
    }
    return true
  }

  if (!auth.user) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  if (to.meta.roles && !to.meta.roles.includes(auth.user.role)) {
    return homeFor(auth.user.role)
  }

  return true
})

export default router
