import request from '@/utils/request'

// 当前登录用户信息（含角色、部门、按钮级权限）
// R2 P0-1：前端权限改为后端驱动 —— 登录后拉一次本接口，用后端返回的
// permissions 替换前端硬编码的 ROLE_PERMS，消除「admin 落 403」。
export function getUserInfo() {
  return request({
    url: '/citms/user/info',
    method: 'get'
  })
}

// 当前用户可见的菜单树（后端按角色授权过滤）
export function getMenuNav() {
  return request({
    url: '/citms/menu/nav',
    method: 'get'
  })
}
