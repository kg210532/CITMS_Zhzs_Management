<template>
  <div class="msg-bell" @click="goToMessages">
    <el-badge :value="msgStore.unread" :hidden="msgStore.unread <= 0" :max="99">
      <el-icon class="bell-icon"><Bell /></el-icon>
    </el-badge>
  </div>
</template>

<script setup>
import { onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { Bell } from '@element-plus/icons-vue'
import { useMessageStore } from '@/store/message'
import { useUserStore } from '@/store/user'

const msgStore = useMessageStore()
const userStore = useUserStore()
const router = useRouter()

let timer = null

onMounted(() => {
  if (!userStore.hasPermi('citms:message:list')) return
  msgStore.refresh()
  timer = setInterval(() => msgStore.refresh(), 30000)
})

onUnmounted(() => {
  if (timer) clearInterval(timer)
})

function goToMessages() {
  router.push('/citms/message')
}
</script>

<style scoped>
.msg-bell {
  cursor: pointer;
  display: flex;
  align-items: center;
}
.bell-icon {
  font-size: 18px;
  color: var(--c-text-secondary);
}
.msg-bell:hover .bell-icon {
  color: var(--c-primary);
}
</style>
