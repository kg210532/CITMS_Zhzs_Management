// 登录态本地标记（无 JWT，真实会话由 JSESSIONID Cookie 维持）
const USER_KEY = 'citms_username'

export function getUsername() {
  return localStorage.getItem(USER_KEY) || ''
}

export function setUsername(name) {
  if (name) localStorage.setItem(USER_KEY, name)
}

// 退出 / 会话失效：清理本地标记（后端会话由服务端控制，前端仅清 Cookie 引用）
export function clearAuth() {
  localStorage.removeItem(USER_KEY)
}

export function isAuthenticated() {
  return !!getUsername()
}
