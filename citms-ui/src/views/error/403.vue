<template>
  <div class="error-page">
    <h1 class="code">403</h1>
    <p class="msg">抱歉，您没有权限访问该页面</p>
    <el-button type="primary" @click="$router.push('/citms/home')">返回首页</el-button>
  </div>
</template>

<script setup>
</script>

<style scoped>
.error-page {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 60vh;
  gap: 16px;
}
.code {
  font-size: 72px;
  font-weight: 700;
  color: var(--c-primary, #2563eb);
  margin: 0;
}
.msg {
  font-size: 16px;
  color: var(--c-text-secondary, #6b7280);
  margin: 0;
}
</style>
