import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'

import App from './App.vue'
import router from './router'

const app = createApp(App)

// 注册 Element Plus
app.use(ElementPlus)
// 注册 Pinia 状态管理
app.use(createPinia())
// 注册路由
app.use(router)

// 全局注册 Element Plus 图标（可按名称直接使用，如 <el-icon><Edit /></el-icon>）
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

app.mount('#app')