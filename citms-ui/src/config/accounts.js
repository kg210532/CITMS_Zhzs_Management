// =====================================================================
// 演示账号 -> 角色映射（用于顶栏角色切换器与显示）
//
// R2 P0-1（批次 1-A）：本文件的角色表**不再是权限来源**。
//   权限判定改为后端驱动：登录后拉 /citms/user/info，用其 permissions
//   （后端 sys_role_menu 的真实授权）判定；见 store/user.js。
//   本表退化为两种用途：
//     ① 顶栏角色名展示与角色切换器（纯展示）；
//     ② 后端不可达时的**降级兜底**（ROLE_PERMS），保证灰度期不白屏。
//   ⚠️ 新建用户（不在下列演示账号中）登录时，roleKey 落为 'guest'，
//      其权限一律以后端为准，不受影响。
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
//
// ⚠️ R2 P0-1（批次 1-A）已降级为**兜底集**：仅在后端 /citms/user/info
//   不可达（store 里的 permissions 为空）时才使用；一旦后端可达，
//   权限一律以后端 sys_role_menu 的真实授权为准（见 store/user.js）。
//   保留原因：灰度期/后端故障时前端不能白屏。
//   与后端 sys_menu.perms + sys_role_menu 授权对齐。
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
    'citms:stat:invest','citms:stat:construct','citms:stat:land',
    // R2 P1-7：删除是独立权限位（把关结论 D-04「删除仅管理员」）
    'citms:invest:delete','citms:construct:delete','citms:land:delete','citms:tax:delete'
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
    'citms:dc:invest','citms:dc:construct','citms:dc:land'
    // R2 P1-8：收回 3 个 citms:stat:* —— PRD 4.2 普通查看员「数据统计」列为「-」
    // （原含 'citms:stat:invest','citms:stat:construct','citms:stat:land'）
    // ⚠️ 后端 sys_role_menu 须同步收回（sql/r4_02_viewer_perm_revoke.sql），两边都要改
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
