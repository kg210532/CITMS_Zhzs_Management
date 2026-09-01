// =====================================================================
// 演示账号 -> 角色映射（用于顶栏角色切换器与显示）
// 说明：后端 RuoYi 4.8.3 非分离版无 JSON getInfo 接口，前端据此展示角色；
// 账号为 P1 阶段建立（密码统一 admin123），每个账号对应单一业务角色。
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

export default DEMO_ACCOUNTS
