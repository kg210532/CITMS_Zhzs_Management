<template>
  <div class="audit-report">
    <!-- 搜索栏 -->
    <el-card shadow="never" class="search-card">
      <el-form :model="queryParams" ref="queryRef" :inline="true" label-width="80px">
        <el-form-item label="业务类型" prop="businessType">
          <el-select v-model="queryParams.businessType" placeholder="全部" clearable style="width:140px">
            <el-option v-for="d in citms_business_type" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="申请类型" prop="applyType">
          <el-select v-model="queryParams.applyType" placeholder="全部" clearable style="width:120px">
            <el-option v-for="d in citms_apply_type" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select v-model="queryParams.status" placeholder="全部" clearable style="width:120px">
            <el-option v-for="d in citms_audit_status" :key="d.value" :label="d.label" :value="d.value" />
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
          <span class="table-card__title">审核记录列表</span>
          <div class="table-card__tools">
            <el-button type="primary" @click="handleAdd">新增申请</el-button>
            <el-button @click="handleExport">导出</el-button>
          </div>
        </div>
      </template>

      <el-table :data="tableData" v-loading="loading" border stripe style="width:100%">
        <el-table-column type="index" label="#" width="50" align="center" />
        <el-table-column prop="auditId" label="审核编号" width="160" />
        <el-table-column label="业务类型" width="120">
          <template #default="{ row }"><dict-tag type="citms_business_type" :value="row.businessType" /></template>
        </el-table-column>
        <el-table-column label="申请类型" width="100">
          <template #default="{ row }"><dict-tag type="citms_apply_type" :value="row.applyType" /></template>
        </el-table-column>
        <el-table-column prop="applicantId" label="申请人ID" width="100" align="center" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><dict-tag type="citms_audit_status" :value="row.status" /></template>
        </el-table-column>
        <el-table-column label="审核结果" width="100">
          <template #default="{ row }">
            <dict-tag v-if="row.auditResult" type="citms_audit_result" :value="row.auditResult" />
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column prop="applyTime" label="申请时间" width="160" />
        <el-table-column prop="auditTime" label="审核时间" width="160" />
        <el-table-column label="操作" width="280" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="info" @click="handleDetail(row)">明细</el-button>
            <el-button link type="primary" v-if="row.status === 'DRAFT'" @click="handleSubmit(row)">提交</el-button>
            <el-button link type="success" v-if="row.status === 'PENDING'" @click="handlePass(row)">通过</el-button>
            <el-button link type="danger" v-if="row.status === 'PENDING'" @click="handleReject(row)">驳回</el-button>
            <el-button link type="primary" v-if="row.status === 'DRAFT'" @click="handleEdit(row)">编辑</el-button>
            <el-button link type="danger" v-if="row.status === 'DRAFT'" @click="handleDelete(row)">删除</el-button>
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
    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="780px" @closed="resetForm" append-to-body>
      <el-form :model="form" ref="formRef" :rules="rules" label-width="120px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="业务类型" prop="businessType">
              <el-select v-model="form.businessType" placeholder="请选择" style="width:100%">
                <el-option v-for="d in citms_business_type" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="申请类型" prop="applyType">
              <el-select v-model="form.applyType" placeholder="请选择" style="width:100%">
                <el-option v-for="d in citms_apply_type" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="业务ID" prop="businessId">
              <el-input v-model.number="form.businessId" type="number" placeholder="关联业务内部ID" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="申请原因" prop="applyReason">
              <el-input v-model="form.applyReason" type="textarea" :rows="3" placeholder="请输入申请原因" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="变更明细" prop="changeDetail">
              <el-input v-model="form.changeDetail" type="textarea" :rows="4" placeholder="ADD/UPDATE 类申请请填写具体变更内容" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">确定</el-button>
      </template>
    </el-dialog>

    <!-- 驳回弹窗 -->
    <el-dialog title="审核驳回" v-model="rejectVisible" width="560px" @closed="rejectForm.opinion = ''" append-to-body>
      <el-form :model="rejectForm" ref="rejectRef" :rules="rejectRules" label-width="100px">
        <el-form-item label="驳回意见" prop="opinion">
          <el-input v-model="rejectForm.opinion" type="textarea" :rows="4" maxlength="500" show-word-limit
            placeholder="驳回意见不得少于 10 个字" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" :loading="rejectSubmitting" @click="confirmReject">确认驳回</el-button>
      </template>
    </el-dialog>

    <!-- 明细弹窗 -->
    <el-dialog title="审核记录明细" v-model="detailVisible" width="720px" append-to-body>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="审核编号">{{ detail.auditId }}</el-descriptions-item>
        <el-descriptions-item label="状态"><dict-tag type="citms_audit_status" :value="detail.status" /></el-descriptions-item>
        <el-descriptions-item label="业务类型"><dict-tag type="citms_business_type" :value="detail.businessType" /></el-descriptions-item>
        <el-descriptions-item label="申请类型"><dict-tag type="citms_apply_type" :value="detail.applyType" /></el-descriptions-item>
        <el-descriptions-item label="业务ID">{{ detail.businessId }}</el-descriptions-item>
        <el-descriptions-item label="申请人ID">{{ detail.applicantId }}</el-descriptions-item>
        <el-descriptions-item label="申请原因" :span="2">{{ detail.applyReason }}</el-descriptions-item>
        <el-descriptions-item label="变更明细" :span="2">{{ detail.changeDetail || '-' }}</el-descriptions-item>
        <el-descriptions-item label="审核结果">
          <dict-tag v-if="detail.auditResult" type="citms_audit_result" :value="detail.auditResult" />
          <span v-else>-</span>
        </el-descriptions-item>
        <el-descriptions-item label="审核人ID">{{ detail.auditorId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="申请时间">{{ detail.applyTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="审核时间">{{ detail.auditTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="审核意见" :span="2">{{ detail.auditOpinion || '-' }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useDict } from '@/composables/useDict'
import {
  listAudit, getAudit, addAudit, editAudit, removeAudit,
  submitAudit, passAudit, rejectAudit, exportAudit
} from '@/api/audit'

const { citms_business_type, citms_apply_type, citms_audit_status, citms_audit_result } =
  useDict('citms_business_type', 'citms_apply_type', 'citms_audit_status', 'citms_audit_result')

const loading = ref(false)
const submitting = ref(false)
const tableData = ref([])
const total = ref(0)
const queryParams = reactive({ pageNum: 1, pageSize: 10, businessType: '', applyType: '', status: '' })

const dialogVisible = ref(false)
const dialogTitle = ref('新增申请')
const isEdit = ref(false)
const formRef = ref(null)

const defaultForm = () => ({
  id: undefined, businessType: 'TAX', applyType: 'ADD', businessId: undefined,
  applyReason: '', changeDetail: ''
})
const form = reactive(defaultForm())
const rules = {
  businessType: [{ required: true, message: '请选择业务类型', trigger: 'change' }],
  applyType: [{ required: true, message: '请选择申请类型', trigger: 'change' }],
  applyReason: [{ required: true, message: '申请原因不能为空', trigger: 'blur' }]
}

const rejectVisible = ref(false)
const rejectSubmitting = ref(false)
const rejectRef = ref(null)
const rejectForm = reactive({ id: undefined, opinion: '' })
const rejectRules = {
  opinion: [
    { required: true, message: '驳回意见不能为空', trigger: 'blur' },
    { min: 10, message: '驳回意见不得少于 10 个字', trigger: 'blur' }
  ]
}

const detailVisible = ref(false)
const detail = reactive({})

function getList() {
  loading.value = true
  listAudit(queryParams).then((res) => {
    tableData.value = res.rows || []
    total.value = res.total || 0
  }).finally(() => { loading.value = false })
}

function handleQuery() { queryParams.pageNum = 1; getList() }
function resetQuery() {
  Object.assign(queryParams, { businessType: '', applyType: '', status: '' })
  handleQuery()
}

function handleAdd() {
  isEdit.value = false
  dialogTitle.value = '新增申请'
  dialogVisible.value = true
}
function handleEdit(row) {
  isEdit.value = true
  dialogTitle.value = '编辑申请'
  getAudit(row.id).then((res) => {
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
    const api = isEdit.value ? editAudit : addAudit
    api({ ...form }).then(() => {
      ElMessage.success(isEdit.value ? '修改成功' : '新增成功')
      dialogVisible.value = false
      getList()
    }).finally(() => { submitting.value = false })
  })
}

function handleDetail(row) {
  getAudit(row.id).then((res) => {
    Object.assign(detail, res.data || {})
    detailVisible.value = true
  })
}
function handleSubmit(row) {
  ElMessageBox.confirm(`确认提交审核申请「${row.auditId}」？提交后进入待审核状态。`, '提示', { type: 'warning' })
    .then(() => submitAudit(row.id)).then(() => { ElMessage.success('已提交，等待审核'); getList() })
    .catch(() => {})
}
function handlePass(row) {
  ElMessageBox.confirm(`确认审核通过「${row.auditId}」？`, '提示', { type: 'warning' })
    .then(() => passAudit(row.id)).then(() => { ElMessage.success('已通过'); getList() })
    .catch(() => {})
}
function handleReject(row) {
  rejectForm.id = row.id
  rejectForm.opinion = ''
  rejectVisible.value = true
}
function confirmReject() {
  rejectRef.value.validate((valid) => {
    if (!valid) return
    rejectSubmitting.value = true
    rejectAudit(rejectForm.id, rejectForm.opinion).then(() => {
      ElMessage.success('已驳回')
      rejectVisible.value = false
      getList()
    }).finally(() => { rejectSubmitting.value = false })
  })
}
function handleDelete(row) {
  ElMessageBox.confirm(`确认删除申请「${row.auditId}」？仅草稿状态可删除。`, '提示', { type: 'warning' })
    .then(() => removeAudit(row.id)).then(() => { ElMessage.success('删除成功'); getList() })
    .catch(() => {})
}
function handleExport() {
  exportAudit(queryParams).then((resp) => {
    const blob = resp.data
    const cd = resp.headers && resp.headers['content-disposition']
    let filename = '审核记录.xlsx'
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
.audit-report { display: flex; flex-direction: column; gap: 14px; }
.search-card :deep(.el-card__body) { padding: 16px 18px 0; }
.table-card__head { display: flex; align-items: center; justify-content: space-between; }
.table-card__title { font-weight: 600; font-size: 15px; }
.table-card__tools { display: flex; gap: 8px; }
.pager { margin-top: 14px; justify-content: flex-end; }
</style>
