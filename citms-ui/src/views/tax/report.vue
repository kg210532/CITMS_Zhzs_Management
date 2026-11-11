<template>
  <div class="tax-report">
    <!-- 搜索栏 -->
    <el-card shadow="never" class="search-card">
      <el-form :model="queryParams" ref="queryRef" :inline="true" label-width="80px">
        <el-form-item label="纳税人名称" prop="enterpriseName">
          <el-input v-model="queryParams.enterpriseName" placeholder="请输入" clearable @keyup.enter="handleQuery" style="width:160px" />
        </el-form-item>
        <el-form-item label="识别号" prop="taxIdNumber">
          <el-input v-model="queryParams.taxIdNumber" placeholder="请输入" clearable style="width:160px" />
        </el-form-item>
        <el-form-item label="税款所属期" prop="taxPeriod">
          <el-input v-model="queryParams.taxPeriod" placeholder="YYYY-MM" clearable style="width:120px" />
        </el-form-item>
        <el-form-item label="税种" prop="taxType">
          <el-select v-model="queryParams.taxType" placeholder="全部" clearable style="width:140px">
            <el-option v-for="d in citms_tax_type" :key="d.value" :label="d.label" :value="d.value" />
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
          <span class="table-card__title">税务数据列表</span>
          <div class="table-card__tools">
            <!-- R2 P1-3（4-F）：裁决 A-03 方案①——本期不交付手填表单，只保留「导入」与「导出」 -->
            <span style="color:#909399;font-size:12px;margin-right:8px;">本期仅支持「导入」上报，手填表单未开放</span>
            <el-button type="primary" disabled title="本期不交付手填表单，请使用「导入」">新增</el-button>
            <el-button @click="handleExport">导出</el-button>
            <el-button @click="handleTemplate">下载模板</el-button>
            <el-button @click="triggerImport">导入</el-button>
            <el-button v-if="hasErrorReport" type="danger" @click="handleDownloadErrorReport">下载错误报告</el-button>
            <input type="file" ref="fileInput" style="display:none" accept=".xlsx,.xls" @change="handleFileChange" />
          </div>
        </div>
      </template>

      <el-table :data="tableData" v-loading="loading" border stripe style="width:100%">
        <el-table-column type="index" label="#" width="50" align="center" />
        <el-table-column prop="taxIdNumber" label="纳税人识别号" width="180" show-overflow-tooltip />
        <el-table-column prop="enterpriseName" label="纳税人名称" min-width="160" show-overflow-tooltip />
        <el-table-column prop="taxPeriod" label="税款所属期" width="100" />
        <el-table-column label="税种" width="140">
          <template #default="{ row }"><dict-tag type="citms_tax_type" :value="row.taxType" /></template>
        </el-table-column>
        <el-table-column prop="taxYear" label="年度" width="70" align="center" />
        <el-table-column prop="taxMonth" label="月份" width="70" align="center" />
        <el-table-column prop="taxAmount" label="实缴(万元)" width="120" align="right" :formatter="(row) => formatWan(row.taxAmount)" />
        <el-table-column prop="districtAmount" label="区级(万元)" width="110" align="right" :formatter="(row) => formatWan(row.districtAmount)" />
        <el-table-column label="审核状态" width="100">
          <template #default="{ row }"><dict-tag type="citms_audit_status" :value="row.auditStatus" /></template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="160" />
        <el-table-column label="操作" width="200" fixed="right" align="center">
          <template #default="{ row }">
            <!-- R2 P1-3（4-F）：手填入口本期关闭（表单未交付），编辑按钮同步置灰 -->
            <el-button link type="primary" disabled title="本期不交付手填表单，请使用「导入」">编辑</el-button>
            <!-- R2 P1-7：删除按独立权限位显示（把关结论 D-04：无 OP_DELETE 权限不显示） -->
            <el-button v-if="canDelete" link type="danger" @click="handleDelete(row)">删除</el-button>
            <el-button link type="info" disabled title="功能建设中">上报</el-button>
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
            <el-form-item label="纳税人名称" prop="enterpriseName">
              <el-input v-model="form.enterpriseName" placeholder="请输入纳税人名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="纳税人识别号" prop="taxIdNumber">
              <el-input v-model="form.taxIdNumber" placeholder="统一社会信用代码" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="税款所属期" prop="taxPeriod">
              <!-- R2 P1-4：所属期由「纳税年度 + 纳税月份」在服务端唯一派生，
                   表单不再允许自由输入（避免三者打架时以讹传讹）；此处只读回显。 -->
              <el-input :model-value="taxPeriodText" placeholder="由年度与月份自动派生" disabled style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="税种" prop="taxType">
              <el-select v-model="form.taxType" placeholder="请选择" style="width:100%">
                <el-option v-for="d in citms_tax_type" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="纳税年度" prop="taxYear">
              <el-input-number v-model="form.taxYear" :min="2000" :max="2099" controls-position="right" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="纳税月份" prop="taxMonth">
              <el-input-number v-model="form.taxMonth" :min="1" :max="12" controls-position="right" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="实缴金额(万元)" prop="taxAmount">
              <el-input-number v-model="form.taxAmount" :min="0" :precision="2" :step="1" controls-position="right" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="区县级金额(万元)" prop="districtAmount">
              <el-input-number v-model="form.districtAmount" :min="0" :precision="2" :step="1" controls-position="right" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="审核状态" prop="auditStatus">
              <el-select v-model="form.auditStatus" placeholder="请选择" style="width:100%">
                <el-option v-for="d in citms_audit_status" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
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
import { ref, reactive, computed, watch, onMounted } from 'vue'
import { useUserStore } from '@/store/user'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useDict } from '@/composables/useDict'
import { listTax, getTax, addTax, editTax, removeTax, exportTax, importTemplate, importTax, downloadImportErrorReport } from '@/api/tax'
import { saveBlobOrNotify } from '@/utils/download'
import { formatWan } from '@/utils/money'

const { citms_tax_type, citms_audit_status } = useDict('citms_tax_type', 'citms_audit_status')

// R2 P1-7：删除按钮的可见性由后端权限位决定（citms:{module}:delete）
const userStore = useUserStore()
const canDelete = computed(() => userStore.hasPermi('citms:tax:delete'))

const loading = ref(false)
const submitting = ref(false)
const tableData = ref([])
const total = ref(0)
const queryParams = reactive({ pageNum: 1, pageSize: 10, enterpriseName: '', taxIdNumber: '', taxPeriod: '', taxType: '', auditStatus: '' })

const dialogVisible = ref(false)
const dialogTitle = ref('新增税务数据')
const isEdit = ref(false)
const fileInput = ref(null)

const defaultForm = () => ({
  id: undefined, enterpriseName: '', taxIdNumber: '', taxPeriod: '', taxType: 'VAT',
  taxYear: new Date().getFullYear(), taxMonth: new Date().getMonth() + 1,
  taxAmount: 0, districtAmount: 0, auditStatus: 'DRAFT'
})
const form = reactive(defaultForm())
const formRef = ref(null)

// R2 P1-4：税款所属期（yyyy-MM）由「纳税年度 + 纳税月份」派生。
//   表单里只读回显；服务端（TaxPeriodResolver）亦会重新派生并覆盖，
//   前端这里只是让用户看到自己将要提交的值，避免「显示与落库不一致」。
const taxPeriodText = computed(() => {
  const y = form.taxYear
  const m = form.taxMonth
  if (!y || !m) return ''
  return `${y}-${String(m).padStart(2, '0')}`
})
watch(taxPeriodText, (val) => {
  form.taxPeriod = val
})

const rules = {
  enterpriseName: [{ required: true, message: '纳税人名称不能为空', trigger: 'blur' }],
  taxIdNumber: [{ required: true, message: '纳税人识别号不能为空', trigger: 'blur' }],
  // R2 P1-4：税款所属期改为由年度 + 月份派生（只读回显），不再由用户输入，
  //   故移除其必填校验，改为校验年 + 月（服务端亦会兜底校验）。
  taxType: [{ required: true, message: '请选择税种', trigger: 'change' }],
  taxYear: [{ required: true, message: '请填写纳税年度', trigger: 'blur' }],
  taxMonth: [{ required: true, message: '请填写纳税月份', trigger: 'blur' }],
  auditStatus: [{ required: true, message: '请选择审核状态', trigger: 'change' }]
}

function getList() {
  loading.value = true
  listTax(queryParams).then((res) => {
    tableData.value = res.rows || []
    total.value = res.total || 0
  }).finally(() => { loading.value = false })
}

function handleQuery() {
  queryParams.pageNum = 1
  getList()
}

function resetQuery() {
  Object.assign(queryParams, { enterpriseName: '', taxIdNumber: '', taxPeriod: '', taxType: '', auditStatus: '' })
  handleQuery()
}

function handleAdd() {
  isEdit.value = false
  dialogTitle.value = '新增税务数据'
  dialogVisible.value = true
}

function handleEdit(row) {
  isEdit.value = true
  dialogTitle.value = '编辑税务数据'
  getTax(row.id).then((res) => {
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
    const api = isEdit.value ? editTax : addTax
    api({ ...form }).then(() => {
      ElMessage.success(isEdit.value ? '修改成功' : '新增成功')
      dialogVisible.value = false
      getList()
    }).finally(() => { submitting.value = false })
  })
}

function handleDelete(row) {
  ElMessageBox.confirm(`确认删除纳税人「${row.enterpriseName}」该期数据？删除后可在回收站恢复。`, '提示', { type: 'warning' })
    .then(() => removeTax(row.id)).then(() => { ElMessage.success('删除成功'); getList() })
    .catch(() => {})
}

// P11-2/P1-3：超限时后端返回 JSON，需转为提示而不是下载坏文件（见 utils/download.js）
function handleExport() {
  exportTax(queryParams).then((resp) => saveBlobOrNotify(resp, '税务数据.xlsx'))
}

function handleTemplate() {
  importTemplate().then((resp) => {
    const blob = resp.data
    const url = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = '税务数据导入模板.xlsx'
    document.body.appendChild(a)
    a.click()
    document.body.removeChild(a)
    window.URL.revokeObjectURL(url)
  })
}

function triggerImport() {
  fileInput.value && fileInput.value.click()
}

// P7-3: 导入错误报告下载
const hasErrorReport = ref(false)
function handleDownloadErrorReport() {
  downloadImportErrorReport().then((resp) => {
    const blob = resp.data
    const url = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = '税务数据导入错误报告.xlsx'
    document.body.appendChild(a)
    a.click()
    document.body.removeChild(a)
    window.URL.revokeObjectURL(url)
    hasErrorReport.value = false
  }).catch(() => {})
}

function handleFileChange(e) {
  const file = e.target.files && e.target.files[0]
  if (!file) return
  importTax(file, false).then((resp) => {
    const res = resp.data
    if (res && res.code === 0) {
      hasErrorReport.value = res.data === true || res.errorReport === true
      if (hasErrorReport.value) {
        ElMessage.warning(res.msg || '部分数据导入失败')
      } else {
        ElMessage.success(res.msg || '导入成功')
      }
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
.tax-report { display: flex; flex-direction: column; gap: 14px; }
.search-card :deep(.el-card__body) { padding: 16px 18px 0; }
.table-card__head { display: flex; align-items: center; justify-content: space-between; }
.table-card__title { font-weight: 600; font-size: 15px; }
.table-card__tools { display: flex; gap: 8px; }
.pager { margin-top: 14px; justify-content: flex-end; }
</style>
