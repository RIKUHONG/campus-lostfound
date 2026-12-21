import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import 'element-plus/theme-chalk/dark/css-vars.css'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'

import App from './App.vue'
import router from './router'
import { registerNotifyRouter } from '@/composables/useWebSocket'

// 导入全局样式
import '@/styles/index.css'

const app = createApp(App)
const pinia = createPinia()

// 站内通知跳转映射需要判断目标路由是否已注册
registerNotifyRouter(router)

// 注册Element Plus图标
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
    app.component(key, component)
}

// 使用插件
app.use(pinia)
app.use(router)
app.use(ElementPlus)

app.mount('#app')