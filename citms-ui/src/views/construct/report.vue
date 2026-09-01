<template>
  <div class="construct-report">
    <!-- 搜索栏 -->
    <el-card shadow="never" class="search-card">
      <el-form :model="queryParams" ref="queryRef" :inline="true" label-width="80px">
        <el-form-item label="项目名称" prop="projectName">
          <el-input v-model="queryParams.projectName" placeholder="请输入" clearable @keyup.enter="handleQuery" style="width:160px" />
        </el-form-item>
        <el-form-item label="项目编号" prop="projectCode">
          <el-input v-model="queryParams.projectCode" placeholder="JS..." clearable style="width:140px" />
        </el-form-item>
        <el-form-item label="建设单位" prop="constructionUnit">
          <el-input v-model="queryParams.constructionUnit" placeholder="请输入" clearable style="width:140px" />
        </el-form-item>
        <el-form-item label="录入单位" prop="inputUnit">
          <el-select v-model="queryParams.inputUnit" placeholder="全部" clearable style="width:120px">
            <el-option v-for="d in citms_input_unit" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="项目状态" prop="projectStatus">
          <el-select v-model="queryParams.projectStatus" placeholder="全部" clearable style="width:120px">
            <el-option v-for="d in citms_con_status" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="审核状态" prop="auditStatus">
          <el-select v-model="queryParams.auditStatus" placeholder="全部" clearable style="width:120px">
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
          <span class="table-card__title">建设项目列表</span>
          <div class="table-card__tools">
            <el-button type="primary" @click="handleAdd">新增</el-button>
            <el-button @click="handleExport">导出</el-button>
            <el-button @click="handleTemplate">下载模板</el-button>
            <el-button @click="triggerImport">导入</el-button>
            <input type="file" ref="fileInput" style="display:none" accept=".xlsx,.xls" @change="handleFileChange" />
          </div>
        </div>
      </template>

      <el-table :data="tableData" v-loading="loading" border stripe style="width:100%">
        <el-table-column type="index" label="#" width="50" align="center" />
        <el-table-column prop="projectCode" label="项目编号" width="150" />
        <el-table-column prop="projectName" label="项目名称" min-width="160" show-overflow-tooltip />
        <el-table-column prop="constructionUnit" label="建设单位" width="140" show-overflow-tooltip />
        <el-table-column prop="projectAddress" label="所属街道" width="120" show-overflow-tooltip />
        <el-table-column prop="totalInvestment" label="总投资(万元)" width="120" align="right" />
        <el-table-column label="是否完工" width="90" align="center">
          <template #default="{ row }"><dict-tag :value="row.isCompleted" :options="yesNoOptions" /></template>
        </el-table-column>
        <el-table-column label="项目状态" width="100">
          <template #default="{ row }"><dict-tag type="citms_con_status" :value="row.projectStatus" /></template>
        </el-table-column>
        <el-table-column label="审核状态" width="100">
          <template #default="{ row }"><dict-tag type="citms_audit_status" :value="row.auditStatus" /></template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="160" />
        <el-table-column label="操作" width="150" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="handleEdit(row)">编辑</el-button>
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
      <el-form :model="form" ref="formRef" :rules="rules" label-width="140px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="项目名称" prop="projectName">
              <el-input v-model="form.projectName" placeholder="请输入项目名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="项目编号">
              <el-input v-model="form.projectCode" placeholder="保存时自动生成" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="建设单位" prop="constructionUnit">
              <el-input v-model="form.constructionUnit" placeholder="请输入建设单位" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所属街道" prop="projectAddress">
              <el-input v-model="form.projectAddress" placeholder="请输入所属街道" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="项目总投资(万元)" prop="totalInvestment">
              <el-input-number v-model="form.totalInvestment" :min="0" :precision="2" :step="1" controls-position="right" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="已收项目款(万元)" prop="receivedAmount">
              <el-input-number v-model="form.receivedAmount" :min="0" :precision="2" :step="1" controls-position="right" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="已付项目款(万元)" prop="paidAmount">
              <el-input-number v-model="form.paidAmount" :min="0" :precision="2" :step="1" controls-position="right" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="录入单位" prop="inputUnit">
              <el-select v-model="form.inputUnit" placeholder="请选择" style="width:100%">
                <el-option v-for="d in citms_input_unit" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="总承包单位" prop="generalContractor">
              <el-input v-model="form.generalContractor" placeholder="请输入" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="总承包合同额(万元)" prop="generalContractorContract">
              <el-input-number v-model="form.generalContractorContract" :min="0" :precision="2" :step="1" controls-position="right" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="总包已收(万元)" prop="generalContractorReceived">
              <el-input-number v-model="form.generalContractorReceived" :min="0" :precision="2" :step="1" controls-position="right" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="总包已付(万元)" prop="generalContractorPaid">
              <el-input-number v-model="form.generalContractorPaid" :min="0" :precision="2" :step="1" controls-position="right" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="项目状态" prop="projectStatus">
              <el-select v-model="form.projectStatus" placeholder="请选择" style="width:100%">
                <el-option v-for="d in citms_con_status" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="审核状态" prop="auditStatus">
              <el-select v-model="form.auditStatus" placeholder="请选择" style="width:100%">
                <el-option v-for="d in citms_audit_status" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="是否完工">
              <el-switch v-model="form.isCompleted" :active-value="1" :inactive-value="0" />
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
import { listConstruct, getConstruct, addConstruct, editConstruct, removeConstruct, exportConstruct, importTemplate, importConstruct } from '@/api/construct'

const { citms_input_unit, citms_con_status, citms_audit_status } = useDict(
  'citms_input_unit', 'citms_con_status', 'citms_audit_status'
)

const yesNoOptions = [
  { label: '否', value: 0 },
  { label: '是', value: 1 }
]

const loading = ref(false)
const submitting = ref(false)
const tableData = ref([])
const total = ref(0)
const queryParams = reactive({ pageNum: 1, pageSize: 10, projectName: '', projectCode: '', constructionUnit: '', inputUnit: '', projectStatus: '', auditStatus: '' })

const dialogVisible = ref(false)
const dialogTitle = ref('新增建设项目')
const isEdit = ref(false)
const fileInput = ref(null)

const defaultForm = () => ({
  id: undefined, projectName: '', projectCode: '', constructionUnit: '', projectAddress: '',
  totalInvestment: 0, receivedAmount: 0, paidAmount: 0, inputUnit: '', generalContractor: '',
  generalContractorContract: 0, generalContractorReceived: 0, generalContractorPaid: 0,
  projectStatus: 'IN_PROGRESS', auditStatus: 'DRAFT', isCompleted: 0
})
const form = reactive(defaultForm())
const formRef = ref(null)
const rules = {
  projectName: [{ required: true, message: '项目名称不能为空', trigger: 'blur' }],
  constructionUnit: [{ required: true, message: '建设单位不能为空', trigger: 'blur' }],
  projectAddress: [{ required: true, message: '所属街道不能为空', trigger: 'blur' }],
  inputUnit: [{ required: true, message: '请选择录入单位', trigger: 'change' }],
  projectStatus: [{ required: true, message: '请选择项目状态', trigger: 'change' }],
  auditStatus: [{ required: true, message: '请选择审核状态', trigger: 'change' }]
}

function getList() {
  loading.value = true
  listConstruct(queryParams).then((res) => {
    tableData.value = res.rows || []
    total.value = res.total || 0
  }).finally(() => { loading.value = false })
}

function handleQuery() {
  queryParams.pageNum = 1
  getList()
}

function resetQuery() {
  Object.assign(queryParams, { projectName: '', projectCode: '', constructionUnit: '', inputUnit: '', projectStatus: '', auditStatus: '' })
  handleQuery()
}

function handleAdd() {
  isEdit.value = false
  dialogTitle.value = '新增建设项目'
  dialogVisible.value = true
}

function handleEdit(row) {
  isEdit.value = true
  dialogTitle.value = '编辑建设项目'
  getConstruct(row.id).then((res) => {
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
    const api = isEdit.value ? editConstruct : addConstruct
    api({ ...form }).then(() => {
      ElMessage.success(isEdit.value ? '修改成功' : '新增成功')
      dialogVisible.value = false
      getList()
    }).finally(() => { submitting.value = false })
  })
}

function handleDelete(row) {
  ElMessageBox.confirm(`确认删除项目「${row.projectName}」？删除后可在回收站恢复。`, '提示', { type: 'warning' })
    .then(() => removeConstruct(row.id)).then(() => { ElMessage.success('删除成功'); getList() })
    .catch(() => {})
}

function handleExport() {
  exportConstruct(queryParams).then((resp) => {
    const blob = resp.data
    const cd = resp.headers && resp.headers['content-disposition']
    let filename = '建设项目.xlsx'
    if (cd) {
      const m = cd.match(/filename\*?=(?:UTF-8'')?([^;]+)/i)
      if (m) filename = decodeURIComponent(m[1].trim())
    }
    const url = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = filename
    document.body.appendChild(a)
    a.click()
    document.body.removeChild(a)
    window.URL.revokeObjectURL(url)
  })
}

function handleTemplate() {
  importTemplate().then((resp) => {
    const blob = resp.data
    const url = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = '建设项目导入模板.xlsx'
    document.body.appendChild(a)
    a.click()
    document.body.removeChild(a)
    window.URL.revokeObjectURL(url)
  })
}

function triggerImport() {
  fileInput.value && fileInput.value.click()
}

function handleFileChange(e) {
  const file = e.target.files && e.target.files[0]
  if (!file) return
  importConstruct(file, false).then((resp) => {
    const res = resp.data
    if (res && res.code === 0) {
      ElMessage.success(res.msg || '导入成功')
      getList()
    } else {
      ElMessage.error((res && res.msg) || '导入失败')
    }
  }).catch(() => {})
  e.target.value = ''
}

onMounted(() => getList())
</script>

<style scoped>
.construct-report { display: flex; flex-direction: column; gap: 14px; }
.search-card :deep(.el-card__body) { padding: 16px 18px 0; }
.table-card__head { display: flex; align-items: center; justify-content: space-between; }
.table-card__title { font-weight: 600; font-size: 15px; }
.table-card__tools { display: flex; gap: 8px; }
.pager { margin-top: 14px; justify-content: flex-end; }
</style>
