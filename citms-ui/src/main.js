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

// ⚠️ 必须在 app.use(router) 之前恢复动态路由：
// app.use(router) 会立即以「当前 URL」发起首次导航；若此时业务路由尚未注册，
// 该次导航会命中 router 里 catch-all 的 redirect:'/404'（redirect 在导航守卫之前生效），
// 导致「刷新页面 / 直接粘贴深链」100% 落到 404 页（2026-09-14 实测复现，含 /citms/home）。
if (isAuthenticated()) {
  addDynamicRoutes()
}

app.use(router)
app.use(ElementPlus, { locale: zhCn })

// 注册全部 Element Plus 图标，供菜单/按钮动态 <component :is="iconName"> 使用
for (const [name, comp] of Object.entries(ElementPlusIconsVue)) {
  app.component(name, comp)
}

// 预热业务字典（P1 种子）
useDictStore(pinia).init()

app.mount('#app')
