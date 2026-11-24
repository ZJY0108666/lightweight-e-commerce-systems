import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'
import type { Role } from '../types'
import { useAuthStore } from '../stores/auth'
import { homeFor } from '../utils/role'

declare module 'vue-router' {
  interface RouteMeta {
    public?: boolean
    roles?: Role[]
    hideTabbar?: boolean
  }
}

const routes: RouteRecordRaw[] = [
  { path: '/', redirect: '/shops' },
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue'),
    meta: { public: true },
  },
  {
    path: '/shops',
    component: () => import('../layouts/ConsumerLayout.vue'),
    children: [
      {
        path: '',
        name: 'shop-list',
        component: () => import('../views/shop/ShopListView.vue'),
        meta: { public: true },
      },
      {
        path: ':shopId',
        name: 'shop-home',
        component: () => import('../views/shop/ShopHomeView.vue'),
        meta: { public: true },
      },
      {
        path: ':shopId/menu',
        name: 'shop-menu',
        component: () => import('../views/shop/DailyMenuView.vue'),
        meta: { public: true },
      },
      {
        path: ':shopId/plan',
        name: 'shop-plan',
        component: () => import('../views/shop/NutritionPlanView.vue'),
        meta: { roles: ['CONSUMER'], hideTabbar: true },
      },
      {
        path: ':shopId/products',
        name: 'shop-products',
        component: () => import('../views/shop/ProductListView.vue'),
        meta: { public: true },
      },
      {
        path: ':shopId/products/:id',
        name: 'shop-product-detail',
        component: () => import('../views/shop/ProductDetailView.vue'),
        meta: { public: true, hideTabbar: true },
      },
    ],
  },
  {
    path: '/shop',
    component: () => import('../layouts/ConsumerLayout.vue'),
    children: [
      { path: '', redirect: '/shops/1' },
      { path: 'menu', redirect: '/shops/1/menu' },
      { path: 'products', redirect: '/shops/1/products' },
      {
        path: 'products/:id',
        redirect: (to) => `/shops/1/products/${String(to.params.id)}`,
      },
      {
        path: 'cart',
        name: 'shop-cart',
        component: () => import('../views/shop/CartView.vue'),
        meta: { roles: ['CONSUMER'], hideTabbar: true },
      },
      {
        path: 'checkout',
        name: 'shop-checkout',
        component: () => import('../views/shop/CheckoutView.vue'),
        meta: { roles: ['CONSUMER'], hideTabbar: true },
      },
      {
        path: 'pay/:orderNo',
        name: 'shop-pay',
        component: () => import('../views/shop/PaymentView.vue'),
        meta: { roles: ['CONSUMER'], hideTabbar: true },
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
        meta: { roles: ['CONSUMER'], hideTabbar: true },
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
        meta: { roles: ['CONSUMER'], hideTabbar: true },
      },
    ],
  },
  {
    path: '/merchant',
    component: () => import('../layouts/MerchantLayout.vue'),
    meta: { roles: ['MERCHANT'] },
    children: [
      { path: '', redirect: '/merchant/overview' },
      {
        path: 'overview',
        name: 'merchant-overview',
        component: () => import('../views/merchant/MerchantOverviewView.vue'),
      },
      {
        path: 'menu',
        name: 'merchant-menu',
        component: () => import('../views/merchant/MerchantMenuView.vue'),
      },
      {
        path: 'prep',
        name: 'merchant-prep',
        component: () => import('../views/merchant/MerchantPrepView.vue'),
      },
      {
        path: 'pickups',
        name: 'merchant-pickups',
        component: () => import('../views/merchant/MerchantPickupView.vue'),
      },
      {
        path: 'subscriptions',
        name: 'merchant-subscriptions',
        component: () => import('../views/merchant/MerchantSubscriptionsView.vue'),
      },
      {
        path: 'ai',
        name: 'merchant-ai',
        component: () => import('../views/merchant/MerchantAiView.vue'),
      },
      {
        path: 'customers',
        name: 'merchant-customers',
        component: () => import('../views/merchant/MerchantCustomersView.vue'),
      },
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
      {
        path: 'products',
        name: 'merchant-products',
        component: () => import('../views/merchant/MerchantProductsView.vue'),
      },
      {
        path: 'products/new',
        name: 'merchant-product-new',
        component: () => import('../views/merchant/MerchantProductEditView.vue'),
      },
      {
        path: 'products/:id/edit',
        name: 'merchant-product-edit',
        component: () => import('../views/merchant/MerchantProductEditView.vue'),
      },
      {
        path: 'inventory',
        name: 'merchant-inventory',
        component: () => import('../views/merchant/MerchantInventoryView.vue'),
      },
      {
        path: 'reviews',
        name: 'merchant-reviews',
        component: () => import('../views/merchant/MerchantReviewsView.vue'),
      },
      {
        path: 'shop',
        name: 'merchant-shop',
        component: () => import('../views/merchant/MerchantShopView.vue'),
      },
      {
        path: 'messages',
        name: 'merchant-messages',
        component: () => import('../views/merchant/MerchantMessagesView.vue'),
      },
    ],
  },
  {
    path: '/admin',
    component: () => import('../layouts/AdminLayout.vue'),
    meta: { roles: ['ADMIN'] },
    children: [
      {
        path: '',
        name: 'admin-home',
        component: () => import('../views/AdminHomeView.vue'),
      },
      {
        path: 'accounts',
        name: 'admin-accounts',
        component: () => import('../views/admin/AdminAccountsView.vue'),
      },
      {
        path: 'shops',
        name: 'admin-shops',
        component: () => import('../views/admin/AdminShopsView.vue'),
      },
      {
        path: 'catalog',
        name: 'admin-catalog',
        component: () => import('../views/admin/AdminCatalogView.vue'),
      },
      {
        path: 'orders',
        name: 'admin-orders',
        component: () => import('../views/admin/AdminOrdersView.vue'),
      },
      {
        path: 'reviews',
        name: 'admin-reviews',
        component: () => import('../views/admin/AdminReviewsView.vue'),
      },
      {
        path: 'insights',
        name: 'admin-insights',
        component: () => import('../views/admin/AdminInsightsView.vue'),
      },
    ],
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
