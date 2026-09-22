<template>
  <div class="app-container">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span>回收站</span>
          <el-button type="primary" link @click="loadList">刷新</el-button>
        </div>
      </template>

      <el-form :inline="true" :model="query" class="search-form">
        <el-form-item label="业务类型">
          <el-select v-model="query.businessType" placeholder="全部" clearable style="width:160px">
            <el-option label="招商项目" value="INVESTMENT" />
            <el-option label="建设项目" value="CONSTRUCTION" />
            <el-option label="土地出让" value="LAND" />
            <el-option label="税务数据" value="TAX" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.restoreStatus" placeholder="全部" clearable style="width:140px">
            <el-option label="可恢复" value="RESTORABLE" />
            <el-option label="已恢复" value="RESTORED" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="ID / 内容" clearable style="width:180px" @keyup.enter="onSearch" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="onSearch">查询</el-button>
          <el-button @click="onReset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="list" stripe>
        <el-table-column label="业务类型" prop="businessType" width="120" align="center">
          <template #default="{ row }">
            <el-tag size="small">{{ bizLabel(row.businessType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="业务ID" prop="businessId" width="100" align="center" />
        <el-table-column label="删除人" prop="createBy" width="100" align="center" />
        <el-table-column label="删除时间" prop="deleteTime" width="170" align="center" />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.restoreStatus === 'RESTORABLE'" type="warning" size="small">可恢复</el-tag>
            <el-tag v-else type="success" size="small">已恢复</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" align="center">
          <template #default="{ row }">
            <el-button v-if="canQuery" type="primary" link size="small" @click="showDetail(row)">详情</el-button>
            <el-button v-if="canRestore && row.restoreStatus === 'RESTORABLE'" type="success" link size="small" @click="onRestore(row)">恢复</el-button>
            <el-button v-if="canPurge" type="danger" link size="small" @click="onPurge(row)">彻底删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        class="pagination"
        background
        layout="total, prev, pager, next"
        :total="total"
        :current-page="query.pageNum"
        :page-size="query.pageSize"
        @current-change="onPageChange"
      />
    </el-card>

    <!-- 快照详情抽屉 -->
    <el-drawer v-model="drawerVisible" title="数据快照" size="550px">
      <div v-if="detail" class="snapshot-panel">
        <p><b>业务类型：</b>{{ bizLabel(detail.businessType) }}</p>
        <p><b>业务ID：</b>{{ detail.businessId }}</p>
        <p><b>删除时间：</b>{{ detail.deleteTime }}</p>
        <p><b>状态：</b>{{ detail.restoreStatus === 'RESTORABLE' ? '可恢复' : '已恢复' }}</p>
        <el-divider />
        <pre class="json-pre">{{ formattedJson }}</pre>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, reactive, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listRecycle, getRecycle, restoreRecycle, purgeRecycle } from '@/api/recycle'
import { useUserStore } from '@/store/user'

const userStore = useUserStore()
const canQuery = computed(() => userStore.hasPermi('citms:recycle:query'))
const canRestore = computed(() => userStore.hasPermi('citms:recycle:restore'))
const canPurge = computed(() => userStore.hasPermi('citms:recycle:purge'))

const loading = ref(false)
const list = ref([])
const total = ref(0)
const drawerVisible = ref(false)
const detail = ref(null)

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  businessType: '',
  restoreStatus: '',
  keyword: ''
})

const bizLabelMap = { INVESTMENT: '招商项目', CONSTRUCTION: '建设项目', LAND: '土地出让', TAX: '税务数据' }
function bizLabel(t) { return bizLabelMap[t] || t }

const formattedJson = computed(() => {
  if (!detail.value || !detail.value.originalData) return ''
  try { return JSON.stringify(JSON.parse(detail.value.originalData), null, 2) } catch { return detail.value.originalData }
})

async function loadList() {
  loading.value = true
  try {
    const res = await listRecycle(query)
    list.value = res.rows || []
    total.value = res.total || 0
  } finally { loading.value = false }
}

function onSearch() { query.pageNum = 1; loadList() }
function onReset() { Object.assign(query, { pageNum: 1, businessType: '', restoreStatus: '', keyword: '' }); loadList() }
function onPageChange(p) { query.pageNum = p; loadList() }

async function showDetail(row) {
  const res = await getRecycle(row.recycleId)
  detail.value = res.data
  drawerVisible.value = true
}

async function onRestore(row) {
  await ElMessageBox.confirm('确认恢复该业务记录？', '提示', { type: 'warning' })
  await restoreRecycle(row.recycleId)
  ElMessage.success('恢复成功')
  loadList()
}

async function onPurge(row) {
  await ElMessageBox.confirm('彻底删除后不可恢复，确认？', '警告', { type: 'error' })
  await purgeRecycle(row.recycleId)
  ElMessage.success('已彻底删除')
  loadList()
}

loadList()
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; }
.search-form { margin-bottom: 12px; }
.pagination { margin-top: 16px; justify-content: flex-end; }
.snapshot-panel p { margin: 4px 0; }
.json-pre { background: #f5f7fa; padding: 12px; border-radius: 4px; font-size: 12px; max-height: 500px; overflow: auto; white-space: pre-wrap; word-break: break-all; }
</style>
