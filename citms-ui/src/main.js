import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'

import App from './App.vue'
import router from './router'
import { useDictStore } from './store/dict'
import { addDynamicRoutes } from './router'
import { isAuthenticated } from '@/utils/auth'
import './styles/index.css'

const app = createApp(App)
const pinia = createPinia()
app.use(pinia)
app.use(router)
app.use(ElementPlus, { locale: zhCn })

// 注册全部 Element Plus 图标，供菜单/按钮动态 <component :is="iconName"> 使用
for (const [name, comp] of Object.entries(ElementPlusIconsVue)) {
  app.component(name, comp)
}

// 预热业务字典（P1 种子）
useDictStore(pinia).init()

// 刷新场景：已登录则直接恢复动态路由
if (isAuthenticated()) {
  addDynamicRoutes()
}

app.mount('#app')
