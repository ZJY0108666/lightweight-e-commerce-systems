import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { ElMessage } from 'element-plus'
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import 'element-plus/es/components/loading/style/css'
import './style.css'
import App from './App.vue'
import router from './router'

const app = createApp(App)

app.config.errorHandler = (err, _instance, info) => {
  if (import.meta.env.DEV) {
    console.error(`[Vue ErrorHandler] ${info}:`, err)
  }
  const message = err instanceof Error && err.message ? err.message : '页面操作出现异常，请稍后重试'
  ElMessage.error(message)
}

app.use(createPinia())
app.use(router)
app.mount('#app')
