<template>
  <div class="app-container">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span>消息中心</span>
          <div>
            <el-button v-if="canRead" type="primary" link :disabled="!hasUnread" @click="onReadAll">
              全部已读
            </el-button>
            <el-button type="primary" link @click="loadList">刷新</el-button>
          </div>
        </div>
      </template>

      <el-table v-loading="loading" :data="list" stripe>
        <el-table-column label="状态" width="60" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.isRead === 1" size="small" type="info">已读</el-tag>
            <el-tag v-else size="small" type="danger">未读</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="类型" prop="msgType" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="msgTagType(row.msgType)" size="small">{{ msgLabel(row.msgType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="标题" prop="title" min-width="200" show-overflow-tooltip />
        <el-table-column label="内容" prop="content" min-width="300" show-overflow-tooltip />
        <el-table-column label="紧急" width="70" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.level === 'URGENT'" type="warning" size="small">紧急</el-tag>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="时间" prop="createTime" width="170" align="center" />
        <el-table-column label="操作" width="90" align="center">
          <template #default="{ row }">
            <el-button
              v-if="canRead && row.isRead !== 1"
              type="primary"
              link
              size="small"
              @click="onRead(row)"
            >标记已读</el-button>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="pageNum"
        v-model:page-size="pageSize"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        class="pagination"
        @size-change="loadList"
        @current-change="loadList"
      />
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { listMessage, markRead as markReadApi, markAllRead as markAllReadApi } from '@/api/message'
import { useMessageStore } from '@/store/message'
import { useUserStore } from '@/store/user'
import { ElMessage } from 'element-plus'

const userStore = useUserStore()
const canRead = computed(() => userStore.hasPermi('citms:message:read'))
const msgStore = useMessageStore()

const loading = ref(false)
const list = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)

const hasUnread = computed(() => list.value.some((r) => r.isRead !== 1))

const MSG_TYPE_MAP = {
  SYSTEM: { label: '系统', type: 'info' },
  AUDIT: { label: '审核', type: 'warning' },
  REMIND: { label: '提醒', type: '' },
  NOTICE: { label: '公告', type: 'success' },
  OTHER: { label: '其他', type: 'info' }
}

function msgLabel(code) {
  return (MSG_TYPE_MAP[code] || {}).label || code || '-'
}
function msgTagType(code) {
  return (MSG_TYPE_MAP[code] || {}).type || 'info'
}

async function loadList() {
  loading.value = true
  try {
    const res = await listMessage({ pageNum: pageNum.value, pageSize: pageSize.value })
    if (res.code === 0) {
      list.value = res.rows || []
      total.value = res.total || 0
    }
  } finally {
    loading.value = false
  }
}

async function onRead(row) {
  const res = await markReadApi(row.msgId)
  if (res.code === 0) {
    row.isRead = 1
    msgStore.decrement(1)
    ElMessage.success('已标记为已读')
  }
}

async function onReadAll() {
  const res = await markAllReadApi()
  if (res.code === 0) {
    list.value.forEach((r) => (r.isRead = 1))
    msgStore.reset()
    ElMessage.success('全部消息已标记为已读')
  }
}

onMounted(() => {
  loadList()
})
</script>

<style scoped>
.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.pagination {
  margin-top: 16px;
  justify-content: flex-end;
}
.text-muted {
  color: var(--el-text-color-placeholder);
}
</style>
