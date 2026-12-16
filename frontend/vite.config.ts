import vue from '@vitejs/plugin-vue'
import { defineConfig } from 'vite'
import { VitePWA } from 'vite-plugin-pwa'
import Components from 'unplugin-vue-components/vite'
import { ElementPlusResolver } from 'unplugin-vue-components/resolvers'

export default defineConfig({
  plugins: [
    vue(),
    Components({
      dts: 'src/components.d.ts',
      resolvers: [ElementPlusResolver()],
    }),
    VitePWA({
      registerType: 'autoUpdate',
      injectRegister: 'auto',
      includeAssets: ['favicon.svg', 'icons/apple-touch-icon.png'],
      manifest: {
        name: '轻食商城 · 多店点餐',
        short_name: '轻食商城',
        description: '逛多家轻食店铺，按店下单、今日菜单与午餐订阅',
        id: '/shops',
        start_url: '/shops',
        scope: '/',
        display: 'standalone',
        orientation: 'portrait',
        background_color: '#f6f3ea',
        theme_color: '#1f6f5c',
        lang: 'zh-CN',
        dir: 'ltr',
        categories: ['shopping', 'food'],
        icons: [
          {
            src: '/icons/icon-192.png',
            sizes: '192x192',
            type: 'image/png',
            purpose: 'any maskable',
          },
          {
            src: '/icons/icon-512.png',
            sizes: '512x512',
            type: 'image/png',
            purpose: 'any maskable',
          },
        ],
        shortcuts: [
          {
            name: '逛店铺',
            short_name: '店铺',
            url: '/shops',
            description: '选择一家店铺开始点餐',
          },
          {
            name: '我的订单',
            short_name: '订单',
            url: '/shop/orders',
            description: '查看订单与自提状态',
          },
        ],
      },
      workbox: {
        globPatterns: ['**/*.{js,css,html,svg,png,ico,webmanifest}'],
        navigateFallback: '/index.html',
        navigateFallbackDenylist: [
          /^\/api\//,
          /^\/v3\//,
          /^\/swagger-ui/,
          /^\/uploads\//,
        ],
        cleanupOutdatedCaches: true,
        runtimeCaching: [
          {
            urlPattern: ({ url }) => url.pathname.startsWith('/api/'),
            handler: 'NetworkOnly',
          },
          {
            urlPattern: ({ url }) =>
              url.pathname.startsWith('/uploads/') || url.pathname.startsWith('/products/'),
            handler: 'StaleWhileRevalidate',
            options: {
              cacheName: 'ec-media',
              expiration: {
                maxEntries: 120,
                maxAgeSeconds: 60 * 60 * 24 * 30,
              },
            },
          },
        ],
      },
      devOptions: {
        enabled: false,
      },
    }),
  ],
  build: {
    rolldownOptions: {
      output: {
        manualChunks(id) {
          if (id.includes('/node_modules/echarts/') || id.includes('/node_modules/zrender/')) {
            return 'chart-vendor'
          }
          if (id.includes('/node_modules/axios/')) return 'http-vendor'
          if (
            id.includes('/node_modules/vue/') ||
            id.includes('/node_modules/@vue/') ||
            id.includes('/node_modules/vue-router/') ||
            id.includes('/node_modules/pinia/') ||
            id.includes('/node_modules/@pinia/')
          ) {
            return 'vue-vendor'
          }
          return undefined
        },
      },
    },
  },
  server: {
    // 固定 IPv4，避免 localhost 解析到 ::1 时与启动脚本的 127.0.0.1 健康检查不一致
    host: '127.0.0.1',
    port: 5173,
    strictPort: true,
    proxy: {
      '/api': {
        target: process.env.EC_API_TARGET ?? 'http://localhost:8080',
        changeOrigin: true,
      },
      '/uploads': {
        target: process.env.EC_API_TARGET ?? 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
  preview: {
    port: 4173,
    strictPort: true,
    proxy: {
      '/api': {
        target: process.env.EC_API_TARGET ?? 'http://localhost:8080',
        changeOrigin: true,
      },
      '/uploads': {
        target: process.env.EC_API_TARGET ?? 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
