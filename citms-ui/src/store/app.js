import { defineStore } from 'pinia'

export const useAppStore = defineStore('app', {
  state: () => ({
    sidebarCollapsed: false,
    // 内容区水平内边距等统一主题变量可在此扩展
    device: 'desktop'
  }),
  getters: {
    isCollapsed: (s) => s.sidebarCollapsed
  },
  actions: {
    toggleSidebar() {
      this.sidebarCollapsed = !this.sidebarCollapsed
    },
    setSidebar(collapsed) {
      this.sidebarCollapsed = collapsed
    }
  }
})
