<template>
  <aside class="citms-sidebar" :class="{ 'is-collapsed': appStore.isCollapsed }">
    <div class="citms-sidebar__logo">
      <span class="logo-mark">🏛️</span>
      <span v-show="!appStore.isCollapsed" class="logo-text">CitmsSystemManager</span>
    </div>
    <el-scrollbar class="citms-sidebar__scroll">
      <el-menu
        :default-active="activeMenu"
        :collapse="appStore.isCollapsed"
        :collapse-transition="false"
        router
        unique-opened
        class="citms-menu"
      >
        <SidebarItem v-for="menu in menus" :key="menu.id" :item="menu" />
      </el-menu>
    </el-scrollbar>
  </aside>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import SidebarItem from './Item.vue'
import MENU_TREE from '@/config/menu'
import { useAppStore } from '@/store/app'
import { useUserStore } from '@/store/user'

const appStore = useAppStore()
const userStore = useUserStore()
const route = useRoute()

// P8-4: 按权限过滤菜单树（无权限的菜单项不显示）
function filterMenus(nodes) {
  return nodes
    .map((n) => {
      if (n.perms && !userStore.hasPermi(n.perms)) return null
      const children = n.children ? filterMenus(n.children) : undefined
      // 父菜单：子项全部被过滤掉则隐藏自身
      if (n.children && children && children.length === 0) return null
      return { ...n, children }
    })
    .filter(Boolean)
}
const menus = computed(() => filterMenus(MENU_TREE))
const activeMenu = computed(() => route.path)
</script>

<style scoped>
.citms-sidebar {
  width: var(--sidebar-width);
  background: var(--c-sidebar-bg);
  border-right: 1px solid var(--c-border);
  display: flex;
  flex-direction: column;
  transition: width 0.2s ease;
}
.citms-sidebar.is-collapsed {
  width: var(--sidebar-width-collapsed);
}
.citms-sidebar__logo {
  height: var(--navbar-height);
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 18px;
  border-bottom: 1px solid var(--c-border);
  white-space: nowrap;
  overflow: hidden;
}
.logo-mark {
  font-size: 22px;
}
.logo-text {
  font-weight: 600;
  font-size: 15px;
  color: var(--c-text);
  letter-spacing: 0.3px;
}
.citms-sidebar__scroll {
  flex: 1 1 auto;
}
.citms-menu {
  border-right: none;
}
:deep(.el-menu-item.is-active) {
  background: var(--c-sidebar-active-bg);
  color: var(--c-sidebar-active-text);
  border-right: 3px solid var(--c-primary);
}
:deep(.el-menu-item:hover),
:deep(.el-sub-menu__title:hover) {
  background: #f3f4f6;
}
</style>
