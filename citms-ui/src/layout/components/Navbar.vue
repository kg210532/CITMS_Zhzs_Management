<template>
  <header class="citms-navbar">
    <div class="citms-navbar__left">
      <el-icon class="hamburger" @click="appStore.toggleSidebar()">
        <component :is="appStore.isCollapsed ? 'Expand' : 'Fold'" />
      </el-icon>
      <el-breadcrumb separator="/" class="citms-navbar__crumb">
        <el-breadcrumb-item>CitmsSystemManager</el-breadcrumb-item>
        <el-breadcrumb-item v-if="route.meta.title">{{ route.meta.title }}</el-breadcrumb-item>
      </el-breadcrumb>
    </div>
    <div class="citms-navbar__right">
      <RoleSwitch />
      <MessageBell />
      <el-dropdown class="citms-navbar__user" @command="onCommand">
        <span class="user-trigger">
          <el-avatar :size="30" class="user-avatar">{{ avatarText }}</el-avatar>
          <span class="user-name">{{ userStore.username }}</span>
          <el-icon><ArrowDown /></el-icon>
        </span>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="logout">
              <el-icon><SwitchButton /></el-icon> 退出登录
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </header>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import RoleSwitch from './RoleSwitch.vue'
import MessageBell from './MessageBell.vue'
import { useAppStore } from '@/store/app'
import { useUserStore } from '@/store/user'

const appStore = useAppStore()
const userStore = useUserStore()
const route = useRoute()
const router = useRouter()

const avatarText = computed(() => (userStore.username ? userStore.username.charAt(0).toUpperCase() : 'U'))

function onCommand(cmd) {
  if (cmd === 'logout') {
    ElMessageBox.confirm('确认退出当前登录？', '提示', {
      confirmButtonText: '退出',
      cancelButtonText: '取消',
      type: 'warning'
    })
      .then(async () => {
        await userStore.logout()
        router.push('/login')
      })
      .catch(() => {})
  }
}
</script>

<style scoped>
.citms-navbar {
  height: var(--navbar-height);
  background: var(--c-surface);
  border-bottom: 1px solid var(--c-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 18px;
  flex: 0 0 auto;
}
.citms-navbar__left,
.citms-navbar__right {
  display: flex;
  align-items: center;
  gap: 16px;
}
.hamburger {
  font-size: 20px;
  cursor: pointer;
  color: var(--c-text-secondary);
}
.hamburger:hover {
  color: var(--c-primary);
}
.user-trigger {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  outline: none;
}
.user-avatar {
  background: var(--c-primary);
  color: #fff;
  font-size: 13px;
}
.user-name {
  font-size: 14px;
  color: var(--c-text);
}
</style>
