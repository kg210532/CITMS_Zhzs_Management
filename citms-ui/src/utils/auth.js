// 登录态本地标记（无 JWT，真实会话由 JSESSIONID Cookie 维持）
const USER_KEY = 'citms_username'
// 「记住密码」专用：PRD G-01 —— 仅记住账号，不保存密码。
// 独立于会话标记，登出 / 会话失效（clearAuth）时**不得**清除，
// 否则「下次打开登录页自动填充账号」的 PRD 规则会失效。
const REMEMBERED_ACCOUNT_KEY = 'citms_remembered_account'

export function getUsername() {
  return localStorage.getItem(USER_KEY) || ''
}

export function setUsername(name) {
  if (name) localStorage.setItem(USER_KEY, name)
}

// ── 「记住密码」（仅账号）────────────────────────────────────────
export function getRememberedAccount() {
  return localStorage.getItem(REMEMBERED_ACCOUNT_KEY) || ''
}

export function setRememberedAccount(name) {
  if (name) localStorage.setItem(REMEMBERED_ACCOUNT_KEY, name)
  else localStorage.removeItem(REMEMBERED_ACCOUNT_KEY)
}

export function clearRememberedAccount() {
  localStorage.removeItem(REMEMBERED_ACCOUNT_KEY)
}

// 退出 / 会话失效：清理本地标记（后端会话由服务端控制，前端仅清 Cookie 引用）
export function clearAuth() {
  localStorage.removeItem(USER_KEY)
}

export function isAuthenticated() {
  return !!getUsername()
}
