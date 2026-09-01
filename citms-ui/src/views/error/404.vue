<template>
  <div class="notfound">
    <div class="notfound__code">404</div>
    <p class="notfound__text">页面不存在或暂无访问权限</p>
    <el-button type="primary" @click="goHome">返回首页看板</el-button>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
const router = useRouter()
function goHome() {
  router.push('/citms/home')
}
</script>

<style scoped>
.notfound {
  height: 70vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 16px;
}
.notfound__code {
  font-size: 72px;
  font-weight: 800;
  color: #cbd5e1;
  letter-spacing: 4px;
}
.notfound__text {
  margin: 0;
  color: var(--c-text-secondary);
}
</style>
