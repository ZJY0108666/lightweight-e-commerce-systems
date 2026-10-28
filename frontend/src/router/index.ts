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
  { path: '/', redirect: '/shop' },
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue'),
    meta: { public: true },
  },
  {
    path: '/shop',
    component: () => import('../layouts/ConsumerLayout.vue'),
    children: [
      {
        path: '',
        name: 'shop-home',
        component: () => import('../views/shop/ShopHomeView.vue'),
        meta: { public: true },
      },
      {
        path: 'products',
        name: 'shop-products',
        component: () => import('../views/shop/ProductListView.vue'),
        meta: { public: true },
      },
      {
        path: 'products/:id',
        name: 'shop-product-detail',
        component: () => import('../views/shop/ProductDetailView.vue'),
        meta: { public: true },
      },
      {
        path: 'cart',
        name: 'shop-cart',
        component: () => import('../views/shop/CartView.vue'),
        meta: { roles: ['CONSUMER'] },
      },
      {
        path: 'checkout',
        name: 'shop-checkout',
        component: () => import('../views/shop/CheckoutView.vue'),
        meta: { roles: ['CONSUMER'] },
      },
      {
        path: 'pay/:orderNo',
        name: 'shop-pay',
        component: () => import('../views/shop/PaymentView.vue'),
        meta: { roles: ['CONSUMER'] },
      },
      {
        path: 'orders',
        name: 'shop-orders',
        component: () => import('../views/shop/OrderListView.vue'),
        meta: { roles: ['CONSUMER'] },
      },
      {
        path: 'orders/:orderNo',
        name: 'shop-order-detail',
        component: () => import('../views/shop/OrderDetailView.vue'),
        meta: { roles: ['CONSUMER'] },
      },
      {
        path: 'profile',
        name: 'shop-profile',
        component: () => import('../views/shop/ProfileView.vue'),
        meta: { roles: ['CONSUMER'] },
      },
      {
        path: 'after-sales',
        name: 'shop-after-sales',
        component: () => import('../views/shop/AfterSaleListView.vue'),
        meta: { roles: ['CONSUMER'] },
      },
      {
        path: 'after-sales/:afterSaleNo',
        name: 'shop-after-sale-detail',
        component: () => import('../views/shop/AfterSaleDetailView.vue'),
        meta: { roles: ['CONSUMER'] },
      },
    ],
  },
  {
    path: '/merchant',
    component: () => import('../layouts/MerchantLayout.vue'),
    meta: { roles: ['MERCHANT'] },
    children: [
      { path: '', redirect: '/merchant/orders' },
      {
        path: 'orders',
        name: 'merchant-orders',
        component: () => import('../views/merchant/MerchantOrdersView.vue'),
      },
      {
        path: 'after-sales',
        name: 'merchant-after-sales',
        component: () => import('../views/merchant/MerchantAfterSalesView.vue'),
      },
    ],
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
