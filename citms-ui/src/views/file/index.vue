<template>
  <div class="app-container">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span>附件管理</span>
          <div>
            <el-upload
              ref="uploadRef"
              :action="uploadAction"
              :headers="uploadHeaders"
              :data="uploadData"
              :before-upload="onBeforeUpload"
              :on-success="onUploadSuccess"
              :on-error="onUploadError"
              :show-file-list="false"
              accept=".bmp,.gif,.jpg,.jpeg,.png,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.txt,.rar,.zip,.gz,.bz2,.mp4,.avi,.rmvb,.pdf"
            >
              <el-button type="primary" size="small" :loading="uploading">上传附件</el-button>
            </el-upload>
            <el-button size="small" @click="loadList">刷新</el-button>
          </div>
        </div>
      </template>

      <el-form :inline="true" :model="queryParams" class="search-form">
        <el-form-item label="业务类型">
          <el-select v-model="queryParams.businessType" placeholder="全部" clearable style="width: 160px">
            <el-option label="招商" value="INVESTMENT" />
            <el-option label="建设" value="CONSTRUCT" />
            <el-option label="土地" value="LAND" />
            <el-option label="税务" value="TAX" />
            <el-option label="公告" value="NOTICE" />
            <el-option label="其他" value="OTHER" />
          </el-select>
        </el-form-item>
        <el-form-item label="文件名">
          <el-input v-model="queryParams.fileName" placeholder="模糊搜索" clearable style="width: 200px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" link @click="loadList">查询</el-button>
          <el-button link @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="list" stripe>
        <el-table-column label="文件名" prop="fileName" min-width="220" show-overflow-tooltip />
        <el-table-column label="业务类型" width="100" align="center">
          <template #default="{ row }">
            <el-tag size="small">{{ bizLabel(row.businessType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="关联ID" prop="businessId" width="80" align="center" />
        <el-table-column label="大小" width="100" align="center">
          <template #default="{ row }">{{ formatSize(row.fileSize) }}</template>
        </el-table-column>
        <el-table-column label="类型" prop="fileType" width="70" align="center" />
        <el-table-column label="上传人" prop="uploadBy" width="100" align="center" />
        <el-table-column label="上传时间" prop="uploadTime" width="170" align="center" />
        <el-table-column label="操作" width="140" align="center">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="onDownload(row)">下载</el-button>
            <el-button
              v-if="canRemove"
              type="danger"
              link
              size="small"
              @click="onRemove(row)"
            >删除</el-button>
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
import { listAttachment, removeAttachment, downloadAttachment, uploadFile, addAttachment } from '@/api/attachment'
import { useUserStore } from '@/store/user'
import { ElMessage, ElMessageBox } from 'element-plus'
import { API_BASE } from '@/config/constants'

const userStore = useUserStore()

const loading = ref(false)
const uploading = ref(false)
const list = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const queryParams = ref({ businessType: '', fileName: '' })

const BIZ_MAP = {
  INVESTMENT: '招商',
  CONSTRUCT: '建设',
  LAND: '土地',
  TAX: '税务',
  NOTICE: '公告',
  OTHER: '其他'
}

function bizLabel(code) {
  return BIZ_MAP[code] || code || '-'
}

function formatSize(bytes) {
  if (bytes == null) return '-'
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB'
  return (bytes / 1024 / 1024).toFixed(1) + ' MB'
}

const canRemove = computed(() => {
  const perms = userStore.permissions || []
  return perms.includes('citms:attachment:report')
})

const uploadAction = computed(() => API_BASE + '/common/upload')
const uploadHeaders = computed(() => ({
  Authorization: 'Bearer ' + (userStore.token || '')
}))
const uploadData = ref({})

async function loadList() {
  loading.value = true
  try {
    const params = { pageNum: pageNum.value, pageSize: pageSize.value }
    if (queryParams.value.businessType) params.businessType = queryParams.value.businessType
    if (queryParams.value.fileName) params.fileName = queryParams.value.fileName
    const res = await listAttachment(params)
    if (res.code === 0) {
      list.value = res.rows || []
      total.value = res.total || 0
    }
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  queryParams.value = { businessType: '', fileName: '' }
  pageNum.value = 1
  loadList()
}

function onBeforeUpload(file) {
  const allowed = ['bmp','gif','jpg','jpeg','png','doc','docx','xls','xlsx','ppt','pptx','txt','rar','zip','gz','bz2','mp4','avi','rmvb','pdf']
  const ext = file.name.split('.').pop().toLowerCase()
  if (!allowed.includes(ext)) {
    ElMessage.error(`不支持的文件类型：${ext}`)
    return false
  }
  if (file.size > 10 * 1024 * 1024) {
    ElMessage.error('文件大小超过限制（最大 10MB）')
    return false
  }
  return true
}

async function onUploadSuccess(resp) {
  uploading.value = false
  if (resp.code === 0) {
    ElMessage.success('文件上传成功，请填写关联信息')
    showLinkDialog(resp.data || resp)
  } else {
    ElMessage.error(resp.msg || '上传失败')
  }
}

function onUploadError() {
  uploading.value = false
  ElMessage.error('文件上传失败')
}

const linkVisible = ref(false)
const linkForm = ref({ businessType: 'INVESTMENT', businessId: '', fileName: '', filePath: '', fileSize: null })

function showLinkDialog(data) {
  linkForm.value = {
    businessType: 'INVESTMENT',
    businessId: '',
    fileName: data.originalFilename || data.fileName || '',
    filePath: data.url || data.fileName || '',
    fileSize: data.fileSize || null
  }
  linkVisible.value = true
}

async function onLinkConfirm() {
  if (!linkForm.value.businessId) {
    ElMessage.warning('请填写关联业务ID')
    return
  }
  const res = await addAttachment({
    businessType: linkForm.value.businessType,
    businessId: Number(linkForm.value.businessId),
    fileName: linkForm.value.fileName,
    filePath: linkForm.value.filePath,
    fileSize: linkForm.value.fileSize
  })
  if (res.code === 0) {
    linkVisible.value = false
    ElMessage.success('附件登记成功')
    loadList()
  }
}

async function onDownload(row) {
  try {
    const res = await downloadAttachment(row.id)
    if (res instanceof Blob && res.type && res.type.includes('application/json')) {
      const text = await res.text()
      const err = JSON.parse(text)
      ElMessage.error(err.msg || '下载失败')
      return
    }
    const url = URL.createObjectURL(res)
    const a = document.createElement('a')
    a.href = url
    a.download = row.fileName
    a.click()
    URL.revokeObjectURL(url)
  } catch (e) {
    ElMessage.error('下载失败：' + (e.message || e))
  }
}

function onRemove(row) {
  ElMessageBox.confirm(`确认删除附件「${row.fileName}」？`, '提示', { type: 'warning' }).then(async () => {
    const res = await removeAttachment(String(row.id))
    if (res.code === 0) {
      ElMessage.success('删除成功')
      loadList()
    }
  }).catch(() => {})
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
.search-form {
  margin-bottom: 8px;
}
.pagination {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>
