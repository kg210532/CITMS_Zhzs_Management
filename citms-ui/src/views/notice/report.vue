<template>
  <div class="notice-report">
    <!-- 搜索栏 -->
    <el-card shadow="never" class="search-card">
      <el-form :model="queryParams" ref="queryRef" :inline="true" label-width="80px">
        <el-form-item label="标题" prop="title">
          <el-input v-model="queryParams.title" placeholder="请输入" clearable @keyup.enter="handleQuery" style="width:160px" />
        </el-form-item>
        <el-form-item label="公告类型" prop="noticeType">
          <el-select v-model="queryParams.noticeType" placeholder="全部" clearable style="width:140px">
            <el-option v-for="d in citms_notice_type" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select v-model="queryParams.status" placeholder="全部" clearable style="width:120px">
            <el-option v-for="d in citms_notice_status" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleQuery">查询</el-button>
          <el-button @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 表格卡片 -->
    <el-card shadow="never" class="table-card">
      <template #header>
        <div class="table-card__head">
          <span class="table-card__title">通知公告列表</span>
          <div class="table-card__tools">
            <el-button type="primary" @click="handleAdd">新增</el-button>
            <el-button @click="handleExport">导出</el-button>
          </div>
        </div>
      </template>

      <el-table :data="tableData" v-loading="loading" border stripe style="width:100%">
        <el-table-column type="index" label="#" width="50" align="center" />
        <el-table-column prop="noticeId" label="公告编号" width="150" />
        <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip />
        <el-table-column label="类型" width="120">
          <template #default="{ row }"><dict-tag type="citms_notice_type" :value="row.noticeType" /></template>
        </el-table-column>
        <el-table-column prop="publisherId" label="发布人ID" width="100" align="center" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><dict-tag type="citms_notice_status" :value="row.status" /></template>
        </el-table-column>
        <el-table-column prop="publishTime" label="发布时间" width="160" />
        <el-table-column label="操作" width="200" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="handleEdit(row)">编辑</el-button>
            <el-button link type="success" v-if="row.status !== 'PUBLISHED'" @click="handlePublish(row)">发布</el-button>
            <el-button link type="warning" v-if="row.status === 'PUBLISHED'" @click="handleWithdraw(row)">撤回</el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        class="pager"
        v-model:current-page="queryParams.pageNum"
        v-model:page-size="queryParams.pageSize"
        :total="total"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        @size-change="getList"
        @current-change="getList"
      />
    </el-card>

    <!-- 新增/编辑弹窗 -->
    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="820px" @closed="resetForm" append-to-body>
      <el-form :model="form" ref="formRef" :rules="rules" label-width="120px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="标题" prop="title">
              <el-input v-model="form.title" placeholder="请输入标题" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="公告类型" prop="noticeType">
              <el-select v-model="form.noticeType" placeholder="请选择" style="width:100%">
                <el-option v-for="d in citms_notice_type" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="提醒方式" prop="remindMethod">
              <el-input v-model="form.remindMethod" placeholder="系统消息/邮件/短信，逗号分隔" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态" prop="status">
              <el-select v-model="form.status" placeholder="请选择" style="width:100%">
                <el-option v-for="d in citms_notice_status" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="公告详情" prop="content">
              <el-input v-model="form.content" type="textarea" :rows="6" placeholder="支持富文本（入库前服务端白名单清洗）" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useDict } from '@/composables/useDict'
import { listNotice, getNotice, addNotice, editNotice, removeNotice, publishNotice, withdrawNotice, exportNotice } from '@/api/notice'

const { citms_notice_type, citms_notice_status } = useDict('citms_notice_type', 'citms_notice_status')

const loading = ref(false)
const submitting = ref(false)
const tableData = ref([])
const total = ref(0)
const queryParams = reactive({ pageNum: 1, pageSize: 10, title: '', noticeType: '', status: '' })

const dialogVisible = ref(false)
const dialogTitle = ref('新增公告')
const isEdit = ref(false)
const formRef = ref(null)

const defaultForm = () => ({
  id: undefined, title: '', noticeType: 'NOTICE', remindMethod: '',
  content: '', status: 'DRAFT'
})
const form = reactive(defaultForm())
const rules = {
  title: [{ required: true, message: '标题不能为空', trigger: 'blur' }],
  noticeType: [{ required: true, message: '请选择公告类型', trigger: 'change' }],
  status: [{ required: true, message: '请选择状态', trigger: 'change' }]
}

function getList() {
  loading.value = true
  listNotice(queryParams).then((res) => {
    tableData.value = res.rows || []
    total.value = res.total || 0
  }).finally(() => { loading.value = false })
}

function handleQuery() { queryParams.pageNum = 1; getList() }
function resetQuery() {
  Object.assign(queryParams, { title: '', noticeType: '', status: '' })
  handleQuery()
}

function handleAdd() {
  isEdit.value = false
  dialogTitle.value = '新增公告'
  dialogVisible.value = true
}
function handleEdit(row) {
  isEdit.value = true
  dialogTitle.value = '编辑公告'
  getNotice(row.id).then((res) => {
    Object.assign(form, defaultForm(), res.data || {})
    dialogVisible.value = true
  })
}
function resetForm() {
  Object.assign(form, defaultForm())
  formRef.value && formRef.value.clearValidate()
}
function submitForm() {
  formRef.value.validate((valid) => {
    if (!valid) return
    submitting.value = true
    const api = isEdit.value ? editNotice : addNotice
    api({ ...form }).then(() => {
      ElMessage.success(isEdit.value ? '修改成功' : '新增成功')
      dialogVisible.value = false
      getList()
    }).finally(() => { submitting.value = false })
  })
}

function handlePublish(row) {
  ElMessageBox.confirm(`确认发布公告「${row.title}」？`, '提示', { type: 'warning' })
    .then(() => publishNotice(row.id)).then(() => { ElMessage.success('已发布'); getList() })
    .catch(() => {})
}
function handleWithdraw(row) {
  ElMessageBox.confirm(`确认撤回公告「${row.title}」？`, '提示', { type: 'warning' })
    .then(() => withdrawNotice(row.id)).then(() => { ElMessage.success('已撤回'); getList() })
    .catch(() => {})
}
function handleDelete(row) {
  ElMessageBox.confirm(`确认删除公告「${row.title}」？`, '提示', { type: 'warning' })
    .then(() => removeNotice(row.id)).then(() => { ElMessage.success('删除成功'); getList() })
    .catch(() => {})
}
function handleExport() {
  exportNotice(queryParams).then((resp) => {
    const blob = resp.data
    const cd = resp.headers && resp.headers['content-disposition']
    let filename = '通知公告.xlsx'
    if (cd) {
      const m = cd.match(/filename\*?=(?:UTF-8'')?([^;]+)/i)
      if (m) filename = decodeURIComponent(m[1].trim())
    }
    const url = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url; a.download = filename
    document.body.appendChild(a); a.click(); document.body.removeChild(a)
    window.URL.revokeObjectURL(url)
  })
}

onMounted(() => getList())
</script>

<style scoped>
.notice-report { display: flex; flex-direction: column; gap: 14px; }
.search-card :deep(.el-card__body) { padding: 16px 18px 0; }
.table-card__head { display: flex; align-items: center; justify-content: space-between; }
.table-card__title { font-weight: 600; font-size: 15px; }
.table-card__tools { display: flex; gap: 8px; }
.pager { margin-top: 14px; justify-content: flex-end; }
</style>
