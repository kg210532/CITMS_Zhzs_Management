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
            <el-button v-if="canReport" type="primary" @click="handleAdd">新增</el-button>
            <el-button v-if="canReport" @click="handleExport">导出</el-button>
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
        <el-table-column label="操作" width="240" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="info" @click="handlePreview(row)">预览</el-button>
            <el-button v-if="canReport" link type="primary" @click="handleEdit(row)">编辑</el-button>
            <el-button v-if="canReport && row.status !== 'PUBLISHED'" link type="success" @click="handlePublish(row)">发布</el-button>
            <el-button v-if="canReport && row.status === 'PUBLISHED'" link type="warning" @click="handleWithdraw(row)">撤回</el-button>
            <el-button v-if="canReport" link type="danger" @click="handleDelete(row)">删除</el-button>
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
              <div class="editor-wrap">
                <Toolbar :editor="editorRef" :defaultConfig="toolbarConfig" mode="default" class="editor-toolbar" />
                <Editor
                  v-model="form.content"
                  :defaultConfig="editorConfig"
                  mode="default"
                  class="editor-content"
                  @onCreated="handleEditorCreated"
                  @onChange="(e) => (editorValue = e.getHtml())"
                />
              </div>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">确定</el-button>
      </template>
    </el-dialog>

    <!-- 富文本预览弹窗 -->
    <el-dialog title="公告预览" v-model="previewVisible" width="720px" append-to-body>
      <div class="preview-box" v-html="sanitizedPreview"></div>
      <template #footer>
        <el-button @click="previewVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useDict } from '@/composables/useDict'
import { useUserStore } from '@/store/user'
import { listNotice, getNotice, addNotice, editNotice, removeNotice, publishNotice, withdrawNotice, exportNotice } from '@/api/notice'
import { Editor, Toolbar } from '@wangeditor/editor-for-vue'
import '@wangeditor/editor/dist/css/style.css'

const userStore = useUserStore()
const canReport = computed(() => userStore.hasPermi('citms:notice:report'))

const { citms_notice_type, citms_notice_status } = useDict('citms_notice_type', 'citms_notice_status')

// ==================== wangEditor 富文本 ====================
const editorRef = ref(null)
let editorInstance = null
const editorValue = ref('')
const toolbarConfig = {
  toolbarKeys: [
    'bold', 'italic', 'underline', 'through', 'color', 'bgColor',
    '|',
    'bulletedList', 'numberedList', 'todo',
    '|',
    'quote', 'codeBlock',
    '|',
    'insertLink', 'uploadImage',
    '|',
    'undo', 'redo',
    '|',
    'fullScreen'
  ]
}
const editorConfig = {
  placeholder: '请输入公告内容（支持富文本，入库前服务端白名单清洗）',
  MAX_LENGTH: 100000
}
function handleEditorCreated(editor) {
  editorInstance = editor
}
onBeforeUnmount(() => {
  if (editorInstance) {
    editorInstance.destroy()
    editorInstance = null
  }
})

// 预览：前端转义双保险（T-12），仅渲染已清洗数据
const previewVisible = ref(false)
const sanitizedPreview = ref('')
function escapeHtml(str) {
  return String(str ?? '')
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;').replace(/'/g, '&#39;')
}
function handlePreview(row) {
  // 后端已 Jsoup 清洗；前端再做一次危险标签/属性剥离防残留（双保险 T-12）
  let html = row.content || ''
  // 剥离 script/style/iframe/object/embed 及 on* event attrs
  html = html.replace(/<\s*(script|style|iframe|object|embed|form)[^>]*>[\s\S]*?<\s*\/\s*\1\s*>/gi, '')
  html = html.replace(/<\s*(script|style|iframe|object|embed|form)[^>]*\/?\s*>/gi, '')
  html = html.replace(/\son\w+\s*=\s*("[^"]*"|'[^']*'|[^\s>]+)/gi, '')
  html = html.replace(/(href|src)\s*=\s*(["']?)\s*(javascript|data):[^"'>]*/gi, '$1=$2#')
  sanitizedPreview.value = html
  previewVisible.value = true
}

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
    nextTick(() => {
      if (editorInstance) editorInstance.setHtml(form.content || '')
    })
  })
}
function resetForm() {
  Object.assign(form, defaultForm())
  formRef.value && formRef.value.clearValidate()
  nextTick(() => {
    if (editorInstance) editorInstance.clear()
  })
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
.editor-wrap { width: 100%; border: 1px solid #dcdfe6; border-radius: 4px; overflow: hidden; }
.editor-toolbar { border-bottom: 1px solid #dcdfe6; }
.editor-content { height: 320px; overflow-y: auto; }
.preview-box { max-height: 60vh; overflow-y: auto; line-height: 1.7; word-break: break-word; }
.preview-box :deep(img) { max-width: 100%; }
.preview-box :deep(table) { border-collapse: collapse; }
.preview-box :deep(td), .preview-box :deep(th) { border: 1px solid #dcdfe6; padding: 4px 8px; }
</style>
