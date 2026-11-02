import { defineStore } from 'pinia'
import { getUsername, setUsername, clearAuth } from '@/utils/auth'
import { resolveAccount, hasPermi } from '@/config/accounts'
import { login as loginApi, logout as logoutApi } from '@/api/login'
import { getUserInfo } from '@/api/user'

export const useUserStore = defineStore('user', {
  state: () => ({
    username: getUsername(),
    role: resolveAccount(getUsername()), // { roleKey, roleLabel, desc }
    roles: [], // 预留：多角色切换
    // ── R2 P0-1：权限改为后端驱动 ──────────────────────────────
    // permissions：后端 /citms/user/info 返回的按钮级权限集合（权威来源）。
    //   空集合 = 后端未就绪（接口不可达/失败），此时 hasPermi 回落 ROLE_PERMS，
    //   保证灰度期不白屏（计划 §1-A 兼容性要点）。
    permissions: new Set(),
    // adminFlag：后端返回的 admin 标志。超管在 sys_role_menu 里未必有
    //   全量授权（实测 admin 仅 13 项，缺 citms:recycle:restore 等），
    //   故 admin 必须走「全放行」分支，否则超管反而看不到回收站恢复按钮。
    adminFlag: false,
    // 后端角色标识（sys_role.role_key，如 citms_admin），仅用于追溯/展示，
    //   不参与权限判定（后端 permissions 才是权威）。
    backendRoleKey: ''
  }),
  getters: {
    isLoggedIn: (s) => !!s.username,
    roleLabel: (s) => s.role.roleLabel,
    // P8-4: 判断当前角色是否持有某权限标识
    // R2 P0-1: 判定来源改为「后端 permissions 优先，未就绪时回落前端 ROLE_PERMS」
    hasPermi: (s) => (perm) => {
      if (!perm) return true
      // ① 超管：后端明确 admin=true → 全放行
      if (s.adminFlag) return true
      // ② 后端权限已就绪 → 以后端为准（前端硬编码表不再作主判据）
      if (s.permissions && s.permissions.size > 0) {
        return s.permissions.has(perm)
      }
      // ③ 后端未就绪 → 回落前端 ROLE_PERMS（灰度期兜底，避免白屏）
      return hasPermi(s.role.roleKey, perm)
    }
  },
  actions: {
    async login(payload) {
      await loginApi(payload)
      // 后端返回成功即已建立会话；本地仅记录用户名用于界面展示
      setUsername(payload.username)
      this.username = payload.username
      this.role = resolveAccount(payload.username)
      this.roles = [this.role]
      // 拉取后端权限（失败不阻断登录 —— 回落 ROLE_PERMS 即可）
      await this.loadPermissions()
      return true
    },
    /**
     * 拉取后端权限并写入 state。
     * 失败时 permissions 保持空 → hasPermi 自动回落前端 ROLE_PERMS。
     */
    async loadPermissions() {
      try {
        const res = await getUserInfo()
        const data = (res && res.data) || {}
        const perms = Array.isArray(data.permissions) ? data.permissions : []
        this.permissions = new Set(perms)
        this.adminFlag = !!data.admin
        const roles = Array.isArray(data.roles) ? data.roles : []
        this.backendRoleKey = roles.length ? (roles[0].roleKey || '') : ''
        // 未知用户（不在 6 个演示账号内）用后端返回的姓名作为顶栏展示，
        // 避免显示成「guest / 未知用户」。
        if (this.role.roleKey === 'guest' && data.userName) {
          this.role = {
            roleKey: 'guest',
            roleLabel: data.userName,
            desc: ''
          }
        }
      } catch (e) {
        // 后端不可达：保持 permissions 为空，hasPermi 回落 ROLE_PERMS
        this.permissions = new Set()
        this.adminFlag = false
      }
      return this.permissions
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
      this.permissions = new Set()
      this.adminFlag = false
      this.backendRoleKey = ''
    },
    // 角色切换（多角色账号使用；演示账号均为单角色，切换即重渲染）
    switchRole(roleKey) {
      const next = this.roles.find((r) => r.roleKey === roleKey) || this.role
      this.role = next
    }
  }
})
