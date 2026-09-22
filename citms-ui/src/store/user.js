import { defineStore } from 'pinia'
import { getUsername, setUsername, clearAuth } from '@/utils/auth'
import { resolveAccount, hasPermi } from '@/config/accounts'
import { login as loginApi, logout as logoutApi } from '@/api/login'

export const useUserStore = defineStore('user', {
  state: () => ({
    username: getUsername(),
    role: resolveAccount(getUsername()), // { roleKey, roleLabel, desc }
    roles: [] // 预留：多角色切换
  }),
  getters: {
    isLoggedIn: (s) => !!s.username,
    roleLabel: (s) => s.role.roleLabel,
    // P8-4: 判断当前角色是否持有某权限标识
    hasPermi: (s) => (perm) => hasPermi(s.role.roleKey, perm)
  },
  actions: {
    async login(payload) {
      await loginApi(payload)
      // 后端返回成功即已建立会话；本地仅记录用户名用于界面展示
      setUsername(payload.username)
      this.username = payload.username
      this.role = resolveAccount(payload.username)
      this.roles = [this.role]
      return true
    },
    async logout() {
      try {
        await logoutApi()
      } catch (e) {
        // 忽略后端异常，前端直接清理
      }
      this.reset()
    },
    reset() {
      clearAuth()
      this.username = ''
      this.role = resolveAccount('')
      this.roles = []
    },
    // 角色切换（多角色账号使用；演示账号均为单角色，切换即重渲染）
    switchRole(roleKey) {
      const next = this.roles.find((r) => r.roleKey === roleKey) || this.role
      this.role = next
    }
  }
})
