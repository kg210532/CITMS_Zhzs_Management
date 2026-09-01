<template>
  <div class="placeholder citms-card">
    <el-icon :size="56" class="placeholder__icon"><Box /></el-icon>
    <h3 class="placeholder__title">{{ title }}</h3>
    <p class="placeholder__desc">该模块将在后续开发阶段实现，当前为占位页。</p>
    <el-button type="primary" plain @click="goHome">返回首页看板</el-button>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()
const title = computed(() => route.meta.title || '功能模块')

function goHome() {
  router.push('/citms/home')
}
</script>

<style scoped>
.placeholder {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  min-height: 60vh;
  gap: 10px;
  padding: 40px;
}
.placeholder__icon {
  color: #cbd5e1;
}
.placeholder__title {
  margin: 4px 0 0;
  font-size: 18px;
  color: var(--c-text);
}
.placeholder__desc {
  margin: 0 0 8px;
  font-size: 13px;
  color: var(--c-text-secondary);
}
</style>
