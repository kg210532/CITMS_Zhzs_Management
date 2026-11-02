// =====================================================================
// CITMS 前端菜单唯一数据源（来自 P1 p1_03_menu_org_user.sql，menu_id ≥ 2000）
// 后端 RuoYi 4.8.3 非分离版无 getRouters 接口，故菜单在前端统一定义，
// 业务页面阶段只需替换 component 指向真实视图即可。
// icon 采用 Element Plus 图标组件名（见 @element-plus/icons-vue）。
// =====================================================================

const MENU_TREE = [
  {
    id: 2000,
    name: '综合治税',
    icon: 'Connection',
    type: 'M',
    children: [
      {
        id: 2001,
        name: '首页看板',
        path: '/citms/home',
        icon: 'HomeFilled',
        type: 'C',
        perms: 'citms:home:view',
        view: 'Dashboard'
      },
      {
        id: 2002,
        name: '信息上报',
        icon: 'EditPen',
        type: 'M',
        children: [
          // R2 P0-1：perms 与后端 sys_menu.perms 对齐（原写 citms:invest:report，
          //   后端 menu_id=2003 实为 citms:invest:list —— 权限改由后端驱动后，
          //   若前端 meta.perms 与后端授权位不一致，路由守卫会用错权限位判定）
          { id: 2003, name: '招商引资项目', path: '/citms/invest/report', icon: 'Flag', type: 'C', perms: 'citms:invest:list', view: 'InvestReport' },
          { id: 2004, name: '建设项目', path: '/citms/construct/report', icon: 'OfficeBuilding', type: 'C', perms: 'citms:construct:list', view: 'ConstructReport' },
          { id: 2005, name: '土地出让', path: '/citms/land/report', icon: 'MapLocation', type: 'C', perms: 'citms:land:list', view: 'LandReport' },
          { id: 2006, name: '税务数据', path: '/citms/tax/report', icon: 'Money', type: 'C', perms: 'citms:tax:list', view: 'TaxReport' }
        ]
      },
      {
        id: 2007,
        name: '信息校对',
        icon: 'Check',
        type: 'M',
        children: [
          { id: 2008, name: '招商项目校对', path: '/citms/invest/verify', icon: 'Flag', type: 'C', perms: 'citms:invest:verify' },
          { id: 2009, name: '建设项目校对', path: '/citms/construct/verify', icon: 'OfficeBuilding', type: 'C', perms: 'citms:construct:verify' },
          { id: 2010, name: '土地校对', path: '/citms/land/verify', icon: 'MapLocation', type: 'C', perms: 'citms:land:verify' }
        ]
      },
      { id: 2011, name: '审核管理', path: '/citms/audit', icon: 'Stamp', type: 'C', perms: 'citms:audit:list', view: 'AuditReport' },
      {
        id: 2012,
        name: '数据中心',
        icon: 'Coin',
        type: 'M',
        children: [
          { id: 2013, name: '招商数据中心', path: '/citms/datacenter/invest', icon: 'Flag', type: 'C', perms: 'citms:dc:invest', view: 'DatacenterInvest' },
          { id: 2014, name: '建设数据中心', path: '/citms/datacenter/construct', icon: 'OfficeBuilding', type: 'C', perms: 'citms:dc:construct', view: 'DatacenterConstruct' },
          { id: 2015, name: '土地数据中心', path: '/citms/datacenter/land', icon: 'MapLocation', type: 'C', perms: 'citms:dc:land', view: 'DatacenterLand' }
        ]
      },
      {
        id: 2016,
        name: '通知公告',
        icon: 'Bell',
        type: 'M',
        children: [
          { id: 2029, name: '公告管理', path: '/citms/notice', icon: 'Bell', type: 'C', perms: 'citms:notice:list', view: 'NoticeReport' },
          { id: 2030, name: '公告类型', path: '/citms/notice/type', icon: 'Collection', type: 'C', perms: 'citms:notice:type', view: 'NoticeType' },
          { id: 2031, name: '消息中心', path: '/citms/message', icon: 'ChatDotSquare', type: 'C', perms: 'citms:message:list', view: 'MessageCenter' },
          { id: 2033, name: '附件管理', path: '/citms/file', icon: 'Paperclip', type: 'C', perms: 'citms:attachment:list', view: 'FileManager' },
          { id: 2034, name: '回收站', path: '/citms/recycle', icon: 'Delete', type: 'C', perms: 'citms:recycle:list', view: 'RecycleBin' }
        ]
      },
      {
        id: 2017,
        name: '数据统计',
        icon: 'TrendCharts',
        type: 'M',
        children: [
          { id: 2018, name: '招商项目分析', path: '/citms/stat/invest', icon: 'Flag', type: 'C', perms: 'citms:stat:invest', view: 'StatInvest' },
          { id: 2019, name: '建设项目分析', path: '/citms/stat/construct', icon: 'OfficeBuilding', type: 'C', perms: 'citms:stat:construct', view: 'StatConstruct' },
          { id: 2020, name: '土地出让分析', path: '/citms/stat/land', icon: 'MapLocation', type: 'C', perms: 'citms:stat:land', view: 'StatLand' }
        ]
      },
      {
        id: 2021,
        name: '系统管理',
        icon: 'Setting',
        type: 'M',
        children: [
          { id: 2022, name: '用户管理', path: '/system/user', icon: 'User', type: 'C', perms: 'system:user:list' },
          { id: 2023, name: '部门管理', path: '/system/dept', icon: 'UserFilled', type: 'C', perms: 'system:dept:list' },
          { id: 2024, name: '角色管理', path: '/system/role', icon: 'UserFilled', type: 'C', perms: 'system:role:list' },
          { id: 2025, name: '菜单管理', path: '/system/menu', icon: 'List', type: 'C', perms: 'system:menu:list' },
          { id: 2026, name: '操作日志', path: '/monitor/operlog', icon: 'Document', type: 'C', perms: 'monitor:operlog:list' },
          { id: 2027, name: '登录日志', path: '/monitor/logininfor', icon: 'SwitchButton', type: 'C', perms: 'monitor:logininfor:list' },
          { id: 2028, name: '字典管理', path: '/system/dict', icon: 'Collection', type: 'C', perms: 'system:dict:list' }
        ]
      }
    ]
  }
]

// 将菜单树拍平为「路由叶子」列表（仅 type === 'C' 的内容页参与路由）
export function flattenContentMenus(tree = MENU_TREE) {
  const out = []
  const walk = (nodes) => {
    nodes.forEach((n) => {
      if (n.type === 'C' && n.path) {
        out.push({
          id: n.id,
          name: n.name,
          path: n.path,
          icon: n.icon,
          perms: n.perms,
          view: n.view || 'Placeholder'
        })
      }
      if (n.children) walk(n.children)
    })
  }
  walk(tree)
  return out
}

export default MENU_TREE
