import { createRouter, createWebHistory } from 'vue-router'
import Login from '@/views/login/index.vue'
import NotFound from '@/views/error/404.vue'
import Forbidden from '@/views/error/403.vue'
import Layout from '@/layout/index.vue'
import { flattenContentMenus } from '@/config/menu'
import { isAuthenticated } from '@/utils/auth'
import { useUserStore } from '@/store/user'

// 视图组件映射：P2 阶段仅首页为真实看板，其余业务/管理页统一占位（后续阶段替换）
const VIEW_MAP = {
  Dashboard: () => import('@/views/dashboard/index.vue'),
  InvestReport: () => import('@/views/invest/report.vue'),
  ConstructReport: () => import('@/views/construct/report.vue'),
  LandReport: () => import('@/views/land/report.vue'),
  TaxReport: () => import('@/views/tax/report.vue'),
  NoticeReport: () => import('@/views/notice/report.vue'),
  NoticeType: () => import('@/views/notice/type.vue'),
  MessageCenter: () => import('@/views/message/index.vue'),
  FileManager: () => import('@/views/file/index.vue'),
  RecycleBin: () => import('@/views/recycle/index.vue'),
  AuditReport: () => import('@/views/audit/report.vue'),
  DatacenterInvest: () => import('@/views/datacenter/invest.vue'),
  DatacenterConstruct: () => import('@/views/datacenter/construct.vue'),
  DatacenterLand: () => import('@/views/datacenter/land.vue'),
  StatInvest: () => import('@/views/stat/invest.vue'),
  StatConstruct: () => import('@/views/stat/construct.vue'),
  StatLand: () => import('@/views/stat/land.vue'),
  Placeholder: () => import('@/views/placeholder/index.vue')
}

// 由菜单配置生成布局路由（所有内容页为 Layout 的子路由，绝对路径挂载）
function buildLayoutRoute() {
  const children = flattenContentMenus().map((m) => ({
    path: m.path,
    name: 'm' + m.id,
    component: VIEW_MAP[m.view] || VIEW_MAP.Placeholder,
    meta: { title: m.name, icon: m.icon, perms: m.perms }
  }))
  return {
    path: '/',
    component: Layout,
    redirect: '/citms/home',
    children
  }
}

const routes = [
  { path: '/login', component: Login, meta: { title: '登录', public: true } },
  { path: '/403', component: Forbidden, meta: { title: '403', public: true } },
  { path: '/404', component: NotFound, meta: { title: '404' } },
  { path: '/:pathMatch(.*)*', redirect: '/404' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

let dynamicAdded = false
export function addDynamicRoutes() {
  if (dynamicAdded) return
  router.addRoute(buildLayoutRoute())
  dynamicAdded = true
}

router.beforeEach((to, from, next) => {
  const authed = isAuthenticated()
  if (to.path === '/login') {
    if (authed) return next('/citms/home')
    return next()
  }
  if (!authed) return next('/login')
  if (!dynamicAdded) {
    addDynamicRoutes()
    return next({ ...to, replace: true })
  }
  // P8-4: 权限守卫 — 路由 meta.perms 存在且当前角色未持有 → 403
  const userStore = useUserStore()
  if (to.meta && to.meta.perms && !userStore.hasPermi(to.meta.perms)) {
    return next('/403')
  }
  next()
})

export default router
