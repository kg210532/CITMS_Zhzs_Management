<template>
  <div class="land-report">
    <!-- 搜索栏 -->
    <el-card shadow="never" class="search-card">
      <el-form :model="queryParams" ref="queryRef" :inline="true" label-width="80px">
        <el-form-item label="地块名称" prop="plotName">
          <el-input v-model="queryParams.plotName" placeholder="请输入" clearable @keyup.enter="handleQuery" style="width:160px" />
        </el-form-item>
        <el-form-item label="地块编号" prop="plotNumber">
          <el-input v-model="queryParams.plotNumber" placeholder="TD..." clearable style="width:140px" />
        </el-form-item>
        <el-form-item label="受让单位" prop="transferee">
          <el-input v-model="queryParams.transferee" placeholder="请输入" clearable style="width:140px" />
        </el-form-item>
        <el-form-item label="地块性质" prop="landNature">
          <el-select v-model="queryParams.landNature" placeholder="全部" clearable style="width:120px">
            <el-option v-for="d in citms_land_nature" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="供地方式" prop="supplyMethod">
          <el-select v-model="queryParams.supplyMethod" placeholder="全部" clearable style="width:120px">
            <el-option v-for="d in citms_supply_method" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="出让状态" prop="transferStatus">
          <el-select v-model="queryParams.transferStatus" placeholder="全部" clearable style="width:120px">
            <el-option v-for="d in citms_land_transfer_status" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="付款状态" prop="paymentStatus">
          <el-select v-model="queryParams.paymentStatus" placeholder="全部" clearable style="width:120px">
            <el-option v-for="d in citms_payment_status" :key="d.value" :label="d.label" :value="d.value" />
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
          <span class="table-card__title">土地出让列表</span>
          <div class="table-card__tools">
            <!-- R2 P1-3（4-F）：裁决 A-03 方案①——本期不交付手填表单，只保留「导入」与「导出」。
                 按钮置灰 + title 说明，与 PRD §1.5/2.1/2.2.3(3)(4)/10.4「仅预留上报入口」一致。 -->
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
        <el-table-column prop="plotNumber" label="地块编号" width="150" />
        <el-table-column prop="plotName" label="地块名称" min-width="160" show-overflow-tooltip />
        <el-table-column label="地块性质" width="100">
          <template #default="{ row }"><dict-tag type="citms_land_nature" :value="row.landNature" /></template>
        </el-table-column>
        <el-table-column label="供地方式" width="100">
          <template #default="{ row }"><dict-tag type="citms_supply_method" :value="row.supplyMethod" /></template>
        </el-table-column>
        <el-table-column prop="landLocation" label="土地位置" width="140" show-overflow-tooltip />
        <el-table-column prop="landArea" label="面积(亩)" width="100" align="right" />
        <el-table-column prop="transferee" label="受让单位" width="140" show-overflow-tooltip />
        <el-table-column prop="transactionPrice" label="出让总额(万元)" width="120" align="right" :formatter="(row) => formatWan(row.transactionPrice)" />
        <el-table-column prop="paidAmount" label="已缴(万元)" width="110" align="right" :formatter="(row) => formatWan(row.paidAmount)" />
        <el-table-column label="出让状态" width="100">
          <template #default="{ row }"><dict-tag type="citms_land_transfer_status" :value="row.transferStatus" /></template>
        </el-table-column>
        <el-table-column label="付款状态" width="100">
          <template #default="{ row }"><dict-tag type="citms_payment_status" :value="row.paymentStatus" /></template>
        </el-table-column>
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
            <el-form-item label="地块名称" prop="plotName">
              <el-input v-model="form.plotName" placeholder="请输入地块名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="地块编号">
              <el-input v-model="form.plotNumber" placeholder="保存时自动生成" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="地块性质" prop="landNature">
              <el-select v-model="form.landNature" placeholder="请选择" style="width:100%">
                <el-option v-for="d in citms_land_nature" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="供地方式" prop="supplyMethod">
              <el-select v-model="form.supplyMethod" placeholder="请选择" style="width:100%">
                <el-option v-for="d in citms_supply_method" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="土地位置" prop="landLocation">
              <el-input v-model="form.landLocation" placeholder="请输入土地位置" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="土地面积(亩)" prop="landArea">
              <el-input-number v-model="form.landArea" :min="0" :precision="2" :step="1" controls-position="right" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="受让单位" prop="transferee">
              <el-input v-model="form.transferee" placeholder="请输入受让单位" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="预计拿地单位" prop="expectedTransferee">
              <el-input v-model="form.expectedTransferee" placeholder="请输入" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="出让总金额(万元)" prop="transactionPrice">
              <el-input-number v-model="form.transactionPrice" :min="0" :precision="2" :step="1" controls-position="right" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="已缴纳金额(万元)" prop="paidAmount">
              <el-input-number v-model="form.paidAmount" :min="0" :precision="2" :step="1" controls-position="right" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="出让状态" prop="transferStatus">
              <el-select v-model="form.transferStatus" placeholder="请选择" style="width:100%">
                <el-option v-for="d in citms_land_transfer_status" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="付款状态" prop="paymentStatus">
              <el-select v-model="form.paymentStatus" placeholder="请选择" style="width:100%">
                <el-option v-for="d in citms_payment_status" :key="d.value" :label="d.label" :value="d.value" />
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
import { ref, reactive, computed, onMounted } from 'vue'
import { useUserStore } from '@/store/user'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useDict } from '@/composables/useDict'
import { listLand, getLand, addLand, editLand, removeLand, exportLand, importTemplate, importLand, downloadImportErrorReport } from '@/api/land'
import { saveBlobOrNotify } from '@/utils/download'
import { formatWan } from '@/utils/money'

const { citms_land_nature, citms_supply_method, citms_land_transfer_status, citms_payment_status, citms_audit_status } = useDict(
  'citms_land_nature', 'citms_supply_method', 'citms_land_transfer_status', 'citms_payment_status', 'citms_audit_status'
)

// R2 P1-7：删除按钮的可见性由后端权限位决定（citms:{module}:delete）
const userStore = useUserStore()
const canDelete = computed(() => userStore.hasPermi('citms:land:delete'))

const loading = ref(false)
const submitting = ref(false)
const tableData = ref([])
const total = ref(0)
const queryParams = reactive({ pageNum: 1, pageSize: 10, plotName: '', plotNumber: '', transferee: '', landNature: '', supplyMethod: '', transferStatus: '', paymentStatus: '', auditStatus: '' })

const dialogVisible = ref(false)
const dialogTitle = ref('新增土地出让')
const isEdit = ref(false)
const fileInput = ref(null)

const defaultForm = () => ({
  id: undefined, plotName: '', plotNumber: '', landNature: 'INDUSTRIAL', supplyMethod: 'LISTING',
  landLocation: '', landArea: 0, transferee: '', expectedTransferee: '',
  transactionPrice: 0, paidAmount: 0, transferStatus: 'LISTING', paymentStatus: 'UNPAID', auditStatus: 'DRAFT'
})
const form = reactive(defaultForm())
const formRef = ref(null)
const rules = {
  plotName: [{ required: true, message: '地块名称不能为空', trigger: 'blur' }],
  landNature: [{ required: true, message: '请选择地块性质', trigger: 'change' }],
  supplyMethod: [{ required: true, message: '请选择供地方式', trigger: 'change' }],
  landLocation: [{ required: true, message: '土地位置不能为空', trigger: 'blur' }],
  transferee: [{ required: true, message: '受让单位不能为空', trigger: 'blur' }],
  transferStatus: [{ required: true, message: '请选择出让状态', trigger: 'change' }],
  paymentStatus: [{ required: true, message: '请选择付款状态', trigger: 'change' }],
  auditStatus: [{ required: true, message: '请选择审核状态', trigger: 'change' }]
}

function getList() {
  loading.value = true
  listLand(queryParams).then((res) => {
    tableData.value = res.rows || []
    total.value = res.total || 0
  }).finally(() => { loading.value = false })
}

function handleQuery() {
  queryParams.pageNum = 1
  getList()
}

function resetQuery() {
  Object.assign(queryParams, { plotName: '', plotNumber: '', transferee: '', landNature: '', supplyMethod: '', transferStatus: '', paymentStatus: '', auditStatus: '' })
  handleQuery()
}

function handleAdd() {
  isEdit.value = false
  dialogTitle.value = '新增土地出让'
  dialogVisible.value = true
}

function handleEdit(row) {
  isEdit.value = true
  dialogTitle.value = '编辑土地出让'
  getLand(row.id).then((res) => {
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
    const api = isEdit.value ? editLand : addLand
    api({ ...form }).then(() => {
      ElMessage.success(isEdit.value ? '修改成功' : '新增成功')
      dialogVisible.value = false
      getList()
    }).finally(() => { submitting.value = false })
  })
}

function handleDelete(row) {
  ElMessageBox.confirm(`确认删除地块「${row.plotName}」？删除后可在回收站恢复。`, '提示', { type: 'warning' })
    .then(() => removeLand(row.id)).then(() => { ElMessage.success('删除成功'); getList() })
    .catch(() => {})
}

// P11-2/P1-3：超限时后端返回 JSON，需转为提示而不是下载坏文件（见 utils/download.js）
function handleExport() {
  exportLand(queryParams).then((resp) => saveBlobOrNotify(resp, '土地出让.xlsx'))
}

function handleTemplate() {
  importTemplate().then((resp) => {
    const blob = resp.data
    const url = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = '土地出让导入模板.xlsx'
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
    a.download = '土地出让导入错误报告.xlsx'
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
  importLand(file, false).then((resp) => {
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
.land-report { display: flex; flex-direction: column; gap: 14px; }
.search-card :deep(.el-card__body) { padding: 16px 18px 0; }
.table-card__head { display: flex; align-items: center; justify-content: space-between; }
.table-card__title { font-weight: 600; font-size: 15px; }
.table-card__tools { display: flex; gap: 8px; }
.pager { margin-top: 14px; justify-content: flex-end; }
</style>
