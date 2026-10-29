// =====================================================================
// 演示账号 -> 角色映射（用于顶栏角色切换器与显示）
// 说明：后端 RuoYi 4.8.3 非分离版无 JSON getInfo 接口，前端据此展示角色；
// 账号为 P1 阶段建立；初始口令由部署方在交付时另行提供（不得写入源码/构建产物）。
// =====================================================================

export const DEMO_ACCOUNTS = {
  admin_citms: { roleKey: 'admin', roleLabel: '系统管理员', desc: '全量菜单与配置权限' },
  reporter1: { roleKey: 'reporter', roleLabel: '信息上报员', desc: '负责各业务模块数据上报' },
  auditor1: { roleKey: 'auditor', roleLabel: '信息审核员', desc: '负责数据校对与审核' },
  analyst1: { roleKey: 'analyst', roleLabel: '数据分析员', desc: '负责数据中心与统计分析' },
  leader1: { roleKey: 'leader', roleLabel: '分管领导', desc: '查看全局看板与审核结论' },
  viewer1: { roleKey: 'viewer', roleLabel: '只读访客', desc: '仅可浏览已发布内容' }
}

// 根据登录用户名推断角色信息（无后端 getInfo 时的兜底展示）
export function resolveAccount(username) {
  if (DEMO_ACCOUNTS[username]) return DEMO_ACCOUNTS[username]
  return { roleKey: 'guest', roleLabel: username || '未知用户', desc: '' }
}

// =====================================================================
// 角色 → 权限标识映射（P8-4 权限与菜单收口）
// 与后端 sys_menu.perms + sys_role_menu 授权对齐。
// admin 角色拥有全部权限（后端 Shiro 直接放行）。
// =====================================================================
const ROLE_PERMS = {
  admin: new Set([
    'citms:invest:list','citms:invest:report','citms:invest:verify',
    'citms:construct:list','citms:construct:report','citms:construct:verify',
    'citms:land:list','citms:land:report','citms:land:verify',
    'citms:tax:list','citms:tax:report',
    'citms:audit:list','citms:audit:report',
    'citms:notice:list','citms:notice:report','citms:notice:type',
    'citms:attachment:list','citms:attachment:report',
    'citms:message:list','citms:message:read',
    'citms:recycle:list','citms:recycle:query','citms:recycle:restore','citms:recycle:purge',
    'citms:home:view',
    'citms:dc:invest','citms:dc:construct','citms:dc:land',
    'citms:stat:invest','citms:stat:construct','citms:stat:land'
  ]),
  reporter: new Set([
    'citms:invest:list','citms:invest:report','citms:invest:verify',
    'citms:construct:list','citms:construct:report','citms:construct:verify',
    'citms:land:list','citms:land:report','citms:land:verify',
    'citms:tax:list','citms:tax:report',
    'citms:notice:list','citms:notice:report','citms:notice:type',
    'citms:attachment:list','citms:attachment:report',
    'citms:message:list','citms:message:read',
    'citms:home:view',
    'citms:dc:invest','citms:dc:construct','citms:dc:land'
  ]),
  auditor: new Set([
    'citms:invest:list','citms:invest:report','citms:invest:verify',
    'citms:construct:list','citms:construct:report','citms:construct:verify',
    'citms:land:list','citms:land:report','citms:land:verify',
    'citms:tax:list','citms:tax:report',
    'citms:audit:list','citms:audit:report',
    'citms:notice:list','citms:notice:report','citms:notice:type',
    'citms:attachment:list','citms:attachment:report',
    'citms:message:list','citms:message:read',
    'citms:home:view',
    'citms:dc:invest','citms:dc:construct','citms:dc:land'
  ]),
  analyst: new Set([
    'citms:invest:list','citms:construct:list','citms:land:list',
    'citms:tax:list',
    'citms:attachment:list',
    'citms:message:list','citms:message:read',
    'citms:home:view',
    'citms:dc:invest','citms:dc:construct','citms:dc:land',
    'citms:stat:invest','citms:stat:construct','citms:stat:land'
  ]),
  leader: new Set([
    'citms:invest:list','citms:construct:list','citms:land:list',
    'citms:tax:list',
    'citms:audit:list','citms:audit:report',
    'citms:notice:list',
    'citms:attachment:list',
    'citms:message:list','citms:message:read',
    'citms:home:view',
    'citms:dc:invest','citms:dc:construct','citms:dc:land',
    'citms:stat:invest','citms:stat:construct','citms:stat:land'
  ]),
  viewer: new Set([
    'citms:invest:list','citms:construct:list','citms:land:list',
    'citms:tax:list',
    'citms:notice:list',
    'citms:attachment:list',
    'citms:message:list','citms:message:read',
    'citms:home:view',
    'citms:dc:invest','citms:dc:construct','citms:dc:land',
    'citms:stat:invest','citms:stat:construct','citms:stat:land'
  ])
}

// 判断角色是否持有某权限标识
export function hasPermi(roleKey, perm) {
  if (!perm) return true
  const set = ROLE_PERMS[roleKey]
  if (set === null) return true // admin
  if (!set) return false // unknown role
  return set.has(perm)
}

export default DEMO_ACCOUNTS
