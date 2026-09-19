<template>
  <el-sub-menu v-if="item.children && item.children.length" :index="String(item.id)">
    <template #title>
      <el-icon v-if="item.icon"><component :is="item.icon" /></el-icon>
      <span>{{ item.name }}</span>
    </template>
    <SidebarItem v-for="child in item.children" :key="child.id" :item="child" />
  </el-sub-menu>
  <el-menu-item v-else :index="item.path">
    <el-icon v-if="item.icon"><component :is="item.icon" /></el-icon>
    <template #title>{{ item.name }}</template>
  </el-menu-item>
</template>

<script>
// 递归组件必须显式声明 name（<script setup> 无文件名推断）
export default { name: 'SidebarItem' }
</script>

<script setup>
defineProps({
  item: { type: Object, required: true }
})
</script>
