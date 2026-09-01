<template>
  <el-dropdown class="role-switch" @command="onSwitch">
    <span class="role-trigger" title="切换角色视图">
      <el-icon><Stamp /></el-icon>
      <span class="role-label">{{ userStore.role.roleLabel }}</span>
      <el-icon><ArrowDown /></el-icon>
    </span>
    <template #dropdown>
      <el-dropdown-menu>
        <el-dropdown-item
          v-for="r in userStore.roles"
          :key="r.roleKey"
          :command="r.roleKey"
          :class="{ 'is-active': r.roleKey === userStore.role.roleKey }"
        >
          <div class="role-item">
            <span>{{ r.roleLabel }}</span>
            <small v-if="r.desc" class="role-desc">{{ r.desc }}</small>
          </div>
        </el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<script setup>
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'

const userStore = useUserStore()

function onSwitch(key) {
  if (key === userStore.role.roleKey) return
  userStore.switchRole(key)
  ElMessage.success(`已切换角色视图：${userStore.role.roleLabel}`)
}
</script>

<style scoped>
.role-trigger {
  display: flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
  padding: 5px 12px;
  border: 1px solid var(--c-border);
  border-radius: 20px;
  color: var(--c-text);
  background: var(--c-bg);
  font-size: 13px;
}
.role-trigger:hover {
  border-color: var(--c-primary);
  color: var(--c-primary);
}
.role-label {
  font-weight: 500;
}
.role-item {
  display: flex;
  flex-direction: column;
  line-height: 1.4;
}
.role-desc {
  color: var(--c-text-secondary);
  font-size: 12px;
}
:deep(.el-dropdown-menu__item.is-active) {
  color: var(--c-primary);
  background: var(--c-primary-soft);
}
</style>
