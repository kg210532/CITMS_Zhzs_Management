import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'

import App from './App.vue'
import router from './router'
import { useDictStore } from './store/dict'
import { useUserStore } from './store/user'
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
//
// R2 P0-1：同时必须在此之前拉取后端权限 —— 权限是「后端驱动」的，
// 若守卫执行时 store 里的 permissions 还没就绪，用户刷新页面会被误判为无权 → 落 403。
// 因此这里把 bootstrap 改成异步：先 await 权限，再注册路由，再挂载。
async function bootstrap() {
  if (isAuthenticated()) {
    // 拉后端权限（失败不阻断：store 内部会回落前端 ROLE_PERMS）
    await useUserStore(pinia).loadPermissions()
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
}

bootstrap()
