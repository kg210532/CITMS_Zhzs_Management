<template>
  <div class="invest-report">
    <!-- 搜索栏 -->
    <el-card shadow="never" class="search-card">
      <el-form :model="queryParams" ref="queryRef" :inline="true" label-width="80px">
        <el-form-item label="项目名称" prop="projectName">
          <el-input v-model="queryParams.projectName" placeholder="请输入" clearable @keyup.enter="handleQuery" style="width:160px" />
        </el-form-item>
        <el-form-item label="项目编号" prop="projectCode">
          <el-input v-model="queryParams.projectCode" placeholder="ZS..." clearable style="width:140px" />
        </el-form-item>
        <el-form-item label="行业类别" prop="industryType">
          <el-select v-model="queryParams.industryType" placeholder="全部" clearable style="width:140px">
            <el-option v-for="d in citms_industry" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="所在区域" prop="area">
          <el-select v-model="queryParams.area" placeholder="全部" clearable style="width:120px">
            <el-option v-for="d in citms_area" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="录入单位" prop="inputUnit">
          <el-select v-model="queryParams.inputUnit" placeholder="全部" clearable style="width:120px">
            <el-option v-for="d in citms_input_unit" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="项目状态" prop="projectStatus">
          <el-select v-model="queryParams.projectStatus" placeholder="全部" clearable style="width:120px">
            <el-option v-for="d in citms_inv_status" :key="d.value" :label="d.label" :value="d.value" />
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
          <span class="table-card__title">招商引资项目列表</span>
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
        <!-- R2 P1-6（4-D）：PRD 要求的「公司注册名」列，实体/DDL 已有 company_name -->
        <el-table-column prop="companyName" label="公司注册名" min-width="160" show-overflow-tooltip />
        <el-table-column label="行业类别" width="110">
          <template #default="{ row }"><dict-tag type="citms_industry" :value="row.industryType" /></template>
        </el-table-column>
        <el-table-column prop="investmentAmount" label="投资金额(万元)" width="120" align="right" :formatter="(row) => formatWan(row.investmentAmount)" />
        <el-table-column prop="projectAddress" label="所在街道" width="120" show-overflow-tooltip />
        <el-table-column label="区域" width="90">
          <template #default="{ row }"><dict-tag type="citms_area" :value="row.area" /></template>
        </el-table-column>
        <el-table-column label="项目状态" width="100">
          <template #default="{ row }"><dict-tag type="citms_inv_status" :value="row.projectStatus" /></template>
        </el-table-column>
        <el-table-column label="审核状态" width="100">
          <template #default="{ row }"><dict-tag type="citms_audit_status" :value="row.auditStatus" /></template>
        </el-table-column>
        <el-table-column prop="financePerson" label="财务负责人" width="110" />
        <!-- R2 P1-6（4-D）：PRD 要求的「签约时间」列，实体/DDL 已有 sign_time -->
        <el-table-column prop="signTime" label="签约时间" width="120" />
        <el-table-column prop="createTime" label="创建时间" width="160" />
        <el-table-column label="操作" width="220" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="handleEdit(row)">编辑</el-button>
            <el-button v-if="row.auditStatus === 'DRAFT' || row.auditStatus === 'REJECTED'" link type="warning" @click="handleSubmitToAudit(row)">提交审核</el-button>
            <el-button v-if="row.auditStatus === 'APPROVED' || row.auditStatus === 'PENDING'" link type="info" @click="handleViewChanges(row)">变更明细</el-button>
            <!-- R2 P1-7：删除按独立权限位显示（把关结论 D-04：无 OP_DELETE 权限不显示） -->
            <el-button v-if="canDelete" link type="danger" @click="handleDelete(row)">删除</el-button>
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
      <el-form :model="form" ref="formRef" :rules="rules" label-width="130px">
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
            <el-form-item label="行业类别" prop="industryType">
              <el-select v-model="form.industryType" placeholder="请选择" style="width:100%">
                <el-option v-for="d in citms_industry" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所在区域" prop="area">
              <el-select v-model="form.area" placeholder="请选择" style="width:100%">
                <el-option v-for="d in citms_area" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="投资金额(万元)" prop="investmentAmount">
              <el-input-number v-model="form.investmentAmount" :min="0" :precision="2" :step="1" controls-position="right" style="width:100%" />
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
            <el-form-item label="所在街道" prop="projectAddress">
              <el-input v-model="form.projectAddress" placeholder="请输入" />
            </el-form-item>
          </el-col>
          <!-- R2 P1-5（4-C）：PRD 字段「邮编」，DDL 列 postal_code，非必填 -->
          <el-col :span="12">
            <el-form-item label="邮编" prop="postalCode">
              <el-input v-model="form.postalCode" placeholder="请输入" />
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
            <el-form-item label="财务负责人" prop="financePerson">
              <el-input v-model="form.financePerson" placeholder="请输入" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="财务电话" prop="financePhone">
              <el-input v-model="form.financePhone" placeholder="请输入" />
            </el-form-item>
          </el-col>
          <!-- R2 P1-5（4-C）：PRD 字段「开户银行 / 银行账号 / 发票抬头」，DDL 已有列，非必填 -->
          <el-col :span="12">
            <el-form-item label="开户银行" prop="bankName">
              <el-input v-model="form.bankName" placeholder="请输入" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="银行账号" prop="bankAccount">
              <el-input v-model="form.bankAccount" placeholder="请输入" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="发票抬头" prop="invoiceTitle">
              <el-input v-model="form.invoiceTitle" placeholder="请输入" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="项目负责人" prop="contactPerson">
              <el-input v-model="form.contactPerson" placeholder="请输入项目负责人" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="负责人联系方式" prop="contactPhone">
              <el-input v-model="form.contactPhone" placeholder="请输入联系方式" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="总承包负责人" prop="generalContractorPerson">
              <el-input v-model="form.generalContractorPerson" placeholder="请输入" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="总承包合同额(万元)" prop="generalContractorContract">
              <el-input-number v-model="form.generalContractorContract" :min="0" :precision="2" :step="1" controls-position="right" style="width:100%" />
            </el-form-item>
          </el-col>
          <!-- R2 P1-5（4-C）：PRD 字段「总承包单位已收/已付项目款」「总承包单位录入单位」，
               DDL 列 general_contractor_received / _paid / _input_unit 已存在，非必填 -->
          <el-col :span="12">
            <el-form-item label="总包已收项目款(万元)" prop="generalContractorReceived">
              <el-input-number v-model="form.generalContractorReceived" :min="0" :precision="2" :step="1" controls-position="right" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="总包已付项目款(万元)" prop="generalContractorPaid">
              <el-input-number v-model="form.generalContractorPaid" :min="0" :precision="2" :step="1" controls-position="right" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="总包录入单位" prop="generalContractorInputUnit">
              <el-input v-model="form.generalContractorInputUnit" placeholder="请输入" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="工程进展投资(万元)" prop="progressInvestment">
              <el-input-number v-model="form.progressInvestment" :min="0" :precision="2" :step="1" controls-position="right" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="项目状态" prop="projectStatus">
              <el-select v-model="form.projectStatus" placeholder="请选择" style="width:100%">
                <el-option v-for="d in citms_inv_status" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="审核状态" prop="auditStatus">
              <!-- R2 P0-2：审核态是流程态，只能由审核引擎改写，业务表单不得写入。
                   原为可编辑下拉，前端可传 auditStatus=APPROVED 伪造「审核通过」。
                   现改为只读展示：新增时固定显示「草稿」，编辑时显示库内当前值。 -->
              <dict-tag type="citms_audit_status" :value="form.auditStatus" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="签约时间">
              <el-date-picker v-model="form.signTime" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="形象进度" prop="generalContractorProgress">
              <el-input v-model="form.generalContractorProgress" placeholder="请输入" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="公司名称">
              <el-input v-model="form.companyName" placeholder="请输入" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="建设单位">
              <el-input v-model="form.constructionUnitName" placeholder="请输入" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="是否完工">
              <el-switch v-model="form.isCompleted" :active-value="1" :inactive-value="0" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="拟签合同">
              <el-switch v-model="form.isIntendedContract" :active-value="1" :inactive-value="0" />
            </el-form-item>
          </el-col>
          <!-- R2 P1-5（4-C）：PRD 字段「项目总体概况」，DDL 列 project_content，非必填，长文本 -->
          <el-col :span="24">
            <el-form-item label="项目总体概况" prop="projectContent">
              <el-input v-model="form.projectContent" type="textarea" :rows="3" placeholder="请输入项目总体概况" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="协议约定">
              <el-input v-model="form.agreementContent" type="textarea" :rows="2" placeholder="协议约定考核指标与招商政策" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <!-- P5 T2: 附件管理；R2 P2-2（3-B）：显示条件由 isEdit && form.id 改为 form.id
           —— 新增保存成功后自动切编辑态，form.id 已有值 → 附件区随即出现 -->
      <div v-if="form.id" class="attach-section">
        <div class="attach-section__head">
          <div class="attach-section__title-wrap">
            <span class="attach-section__title">项目附件</span>
            <span class="attach-section__hint">附件需先保存基本信息后再上传</span>
          </div>
          <el-upload
            :action="uploadUrl"
            :with-credentials="true"
            :show-file-list="false"
            :on-success="handleUploadSuccess"
            :on-error="handleUploadError"
            :before-upload="beforeUpload"
          >
            <el-button type="primary" size="small" :loading="uploading">上传附件</el-button>
          </el-upload>
        </div>
        <el-table v-if="attachments.length" :data="attachments" border size="small" style="width:100%">
          <el-table-column label="文件名" min-width="220" show-overflow-tooltip>
            <template #default="{ row }">
              <el-button link type="primary" @click="handleDownloadAttachment(row)">{{ row.fileName }}</el-button>
            </template>
          </el-table-column>
          <el-table-column label="大小" width="100" align="right">
            <template #default="{ row }">{{ formatSize(row.fileSize) }}</template>
          </el-table-column>
          <el-table-column prop="uploadBy" label="上传人" width="100" />
          <el-table-column prop="uploadTime" label="上传时间" width="160" />
          <el-table-column label="操作" width="130" align="center">
            <template #default="{ row }">
              <el-button link type="primary" @click="handleDownloadAttachment(row)">下载</el-button>
              <el-button link type="danger" @click="handleRemoveAttachment(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-else description="暂无附件" :image-size="50" />
      </div>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">确定</el-button>
      </template>
    </el-dialog>

    <!-- R-10: 变更明细查看弹窗 -->
    <el-dialog title="审核变更明细" v-model="changeDialogVisible" width="720px" append-to-body>
      <div v-loading="changeLoading">
        <ChangeCompare :changes="changeDetails" :fieldMeta="changeFieldMeta" />
      </div>
      <template #footer>
        <el-button @click="changeDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useUserStore } from '@/store/user'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useDict } from '@/composables/useDict'
import { listInvest, getInvest, addInvest, editInvest, removeInvest, exportInvest, importTemplate, importInvest } from '@/api/invest'
import { addAndSubmitAudit, getChangeDetails, getAuditFields, listAudit } from '@/api/audit'
import ChangeCompare from '@/components/ChangeCompare.vue'
import { listAttachment, addAttachment, removeAttachment, downloadAttachment, uploadFile } from '@/api/attachment'
import { API_BASE } from '@/config/constants'
import { saveBlobOrNotify } from '@/utils/download'
import { formatWan } from '@/utils/money'

const { citms_industry, citms_area, citms_input_unit, citms_inv_status, citms_audit_status } = useDict(
  'citms_industry', 'citms_area', 'citms_input_unit', 'citms_inv_status', 'citms_audit_status'
)

// R2 P1-7：删除按钮的可见性由后端权限位决定（citms:{module}:delete）
const userStore = useUserStore()
const canDelete = computed(() => userStore.hasPermi('citms:invest:delete'))

const loading = ref(false)
const submitting = ref(false)
const tableData = ref([])
const total = ref(0)
const queryParams = reactive({ pageNum: 1, pageSize: 10, projectName: '', projectCode: '', industryType: '', area: '', inputUnit: '', projectStatus: '', auditStatus: '' })

const dialogVisible = ref(false)
const dialogTitle = ref('新增招商引资项目')
const isEdit = ref(false)
const fileInput = ref(null)

// P5 T2: 附件管理
const attachments = ref([])
const uploading = ref(false)
const uploadUrl = API_BASE + '/common/upload'

// R-10: 变更明细查看
const changeDialogVisible = ref(false)
const changeDetails = ref([])
const changeFieldMeta = ref({})
const changeLoading = ref(false)

const defaultForm = () => ({
  id: undefined, projectName: '', projectCode: '', industryType: '', investmentAmount: 0, receivedAmount: 0,
  paidAmount: 0, projectAddress: '', area: '', inputUnit: '', financePerson: '', financePhone: '',
  contactPerson: '', contactPhone: '',
  generalContractorPerson: '', generalContractorContract: 0, progressInvestment: 0, projectStatus: 'IN_TALK',
  auditStatus: 'DRAFT', signTime: '', generalContractorProgress: '', companyName: '', constructionUnitName: '',
  agreementContent: '', isCompleted: 0, isIntendedContract: 0,
  // R2 P1-5（4-C）：PRD 8 个缺失字段，DDL 列已就绪，全部非必填（金额留 null 表示「未填」而非 0）
  postalCode: '', bankName: '', bankAccount: '', invoiceTitle: '', projectContent: '',
  generalContractorReceived: null, generalContractorPaid: null, generalContractorInputUnit: ''
})
const form = reactive(defaultForm())
const formRef = ref(null)
// R-03: 保存编辑前的原始值，用于提交审核时生成正确的 diff 基线
const originalValues = ref({})
const rules = {
  projectName: [{ required: true, message: '项目名称不能为空', trigger: 'blur' }],
  projectAddress: [{ required: true, message: '所在街道不能为空', trigger: 'blur' }],
  financePerson: [{ required: true, message: '财务负责人不能为空', trigger: 'blur' }],
  financePhone: [{ required: true, message: '财务电话不能为空', trigger: 'blur' }],
  generalContractorPerson: [{ required: true, message: '总承包负责人不能为空', trigger: 'blur' }],
  generalContractorProgress: [{ required: true, message: '形象进度不能为空', trigger: 'blur' }],
  projectStatus: [{ required: true, message: '请选择项目状态', trigger: 'change' }]
  // R2 P0-2：审核状态改为只读展示（表单不再写入审核态），故移除其必填校验
}

function getList() {
  loading.value = true
  listInvest(queryParams).then((res) => {
    tableData.value = res.rows || []
    total.value = res.total || 0
  }).finally(() => { loading.value = false })
}

function handleQuery() {
  queryParams.pageNum = 1
  getList()
}

function resetQuery() {
  Object.assign(queryParams, { projectName: '', projectCode: '', industryType: '', area: '', inputUnit: '', projectStatus: '', auditStatus: '' })
  handleQuery()
}

function handleAdd() {
  isEdit.value = false
  dialogTitle.value = '新增招商引资项目'
  dialogVisible.value = true
}

function handleEdit(row) {
  isEdit.value = true
  dialogTitle.value = '编辑招商引资项目'
  getInvest(row.id).then((res) => {
    Object.assign(form, defaultForm(), res.data || {})
    // R-03: 捕获编辑前的原始值，作为提交审核时的 diff 基线
    originalValues.value = { ...(res.data || {}) }
    dialogVisible.value = true
    loadAttachments(row.id) // P5 T2: 加载该项目附件
  })
}

function resetForm() {
  Object.assign(form, defaultForm())
  originalValues.value = {} // R-03: 清空原始值快照
  attachments.value = [] // P5 T2: 清空附件列表
  formRef.value && formRef.value.clearValidate()
}

function submitForm() {
  formRef.value.validate((valid) => {
    if (!valid) return
    submitting.value = true
    const isAdd = !isEdit.value
    const api = isEdit.value ? editInvest : addInvest
    // R2 P0-2：审核态是流程态，只能由审核引擎改写 —— 前端提交时不再携带 auditStatus。
    // （表单区已改为只读展示；服务端 AuditStatusGuard 亦会强制校验，双保险。）
    const payload = { ...form }
    delete payload.auditStatus
    api(payload).then((res) => {
      if (isAdd) {
        // R2 P2-2（3-B）：新增保存成功后自动切编辑态 —— 后端回传新主键，
        // 借此重新载入记录，附件区（v-if="form.id"）随即出现，用户可继续补传附件。
        const newId = res && res.data
        ElMessage.success('新增成功，请继续上传附件')
        getList()
        if (newId) {
          handleEdit({ id: newId })
        } else {
          dialogVisible.value = false
        }
      } else {
        ElMessage.success('修改成功')
        dialogVisible.value = false
        getList()
      }
    }).finally(() => { submitting.value = false })
  })
}

function handleDelete(row) {
  ElMessageBox.confirm(`确认删除项目「${row.projectName}」？删除后可在回收站恢复。`, '提示', { type: 'warning' })
    .then(() => removeInvest(row.id)).then(() => { ElMessage.success('删除成功'); getList() })
    .catch(() => {})
}

// P5 T3: 提交审核——组装 AuditRecord 并调 /citms/audit/add + /citms/audit/submit/{id}
// R-03: 使用编辑前的原始值作为 diff 基线，确保 P4 引擎能正确生成变更明细
function handleSubmitToAudit(row) {
  // 获取原始值（编辑前快照），若不存在则用当前行值（兼容从列表直接提交）
  const orig = originalValues.value && Object.keys(originalValues.value).length > 0
    ? originalValues.value
    : row

  // 组装 proposedData：当前主表值（用户已保存的新值）
  const proposedData = JSON.stringify({
    projectName: row.projectName || '',
    projectCode: row.projectCode || '',
    industryType: row.industryType || '',
    investmentAmount: row.investmentAmount != null ? String(row.investmentAmount) : '',
    receivedAmount: row.receivedAmount != null ? String(row.receivedAmount) : '',
    paidAmount: row.paidAmount != null ? String(row.paidAmount) : '',
    projectContent: row.projectContent || '',
    projectAddress: row.projectAddress || '',
    area: row.area || '',
    postalCode: row.postalCode || '',
    constructionUnitName: row.constructionUnitName || '',
    financePerson: row.financePerson || '',
    financePhone: row.financePhone || '',
    contactPerson: row.contactPerson || '',
    contactPhone: row.contactPhone || '',
    bankName: row.bankName || '',
    bankAccount: row.bankAccount || '',
    invoiceTitle: row.invoiceTitle || '',
    agreementContent: row.agreementContent || '',
    isIntendedContract: row.isIntendedContract != null ? String(row.isIntendedContract) : '',
    inputUnit: row.inputUnit || '',
    generalContractorPerson: row.generalContractorPerson || '',
    generalContractorProgress: row.generalContractorProgress || '',
    generalContractorContract: row.generalContractorContract != null ? String(row.generalContractorContract) : '',
    generalContractorReceived: row.generalContractorReceived != null ? String(row.generalContractorReceived) : '',
    generalContractorPaid: row.generalContractorPaid != null ? String(row.generalContractorPaid) : '',
    generalContractorInputUnit: row.generalContractorInputUnit || '',
    progressInvestment: row.progressInvestment != null ? String(row.progressInvestment) : '',
    isCompleted: row.isCompleted != null ? String(row.isCompleted) : '',
    projectStatus: row.projectStatus || '',
    companyName: row.companyName || '',
    investorName: row.investorName || '',
    signTime: row.signTime || ''
  })

  // 组装 originalData：编辑前的原始值（作为 P4 diff 的旧值基线）
  const originalData = JSON.stringify({
    projectName: orig.projectName || '',
    projectCode: orig.projectCode || '',
    industryType: orig.industryType || '',
    investmentAmount: orig.investmentAmount != null ? String(orig.investmentAmount) : '',
    receivedAmount: orig.receivedAmount != null ? String(orig.receivedAmount) : '',
    paidAmount: orig.paidAmount != null ? String(orig.paidAmount) : '',
    projectContent: orig.projectContent || '',
    projectAddress: orig.projectAddress || '',
    area: orig.area || '',
    postalCode: orig.postalCode || '',
    constructionUnitName: orig.constructionUnitName || '',
    financePerson: orig.financePerson || '',
    financePhone: orig.financePhone || '',
    contactPerson: orig.contactPerson || '',
    contactPhone: orig.contactPhone || '',
    bankName: orig.bankName || '',
    bankAccount: orig.bankAccount || '',
    invoiceTitle: orig.invoiceTitle || '',
    agreementContent: orig.agreementContent || '',
    isIntendedContract: orig.isIntendedContract != null ? String(orig.isIntendedContract) : '',
    inputUnit: orig.inputUnit || '',
    generalContractorPerson: orig.generalContractorPerson || '',
    generalContractorProgress: orig.generalContractorProgress || '',
    generalContractorContract: orig.generalContractorContract != null ? String(orig.generalContractorContract) : '',
    generalContractorReceived: orig.generalContractorReceived != null ? String(orig.generalContractorReceived) : '',
    generalContractorPaid: orig.generalContractorPaid != null ? String(orig.generalContractorPaid) : '',
    generalContractorInputUnit: orig.generalContractorInputUnit || '',
    progressInvestment: orig.progressInvestment != null ? String(orig.progressInvestment) : '',
    isCompleted: orig.isCompleted != null ? String(orig.isCompleted) : '',
    projectStatus: orig.projectStatus || '',
    companyName: orig.companyName || '',
    investorName: orig.investorName || '',
    signTime: orig.signTime || ''
  })

  const auditPayload = {
    businessType: 'INVESTMENT',
    businessId: row.id,
    applyType: 'UPDATE',
    applyReason: `招商引资项目「${row.projectName}」数据更新申请`,
    changeDetail: '业务页提交审核',
    proposedData: proposedData,
    originalData: originalData  // R-03: 传入原始值作为 diff 基线
  }

  // R-08/R-09: 原子化 add+submit（单事务，不留 DRAFT 残留）
  addAndSubmitAudit(auditPayload).then((res) => {
    ElMessage.success('已提交审核')
    originalValues.value = {} // 清空快照
    getList()
  }).catch((err) => {
    ElMessage.error((err && err.message) || '提交审核失败')
  })
}

// R-10: 查看变更明细
function handleViewChanges(row) {
  changeDialogVisible.value = true
  changeLoading.value = true
  changeDetails.value = []
  changeFieldMeta.value = {}
  // 先获取字段元信息，再获取变更明细
  getAuditFields('INVESTMENT').then((res) => {
    const fields = res.data || res.rows || []
    const meta = {}
    fields.forEach((f) => { meta[f.name] = f })
    changeFieldMeta.value = meta
  }).catch(() => {})
  // 查询该业务ID最新的审核记录
  listAudit({ businessType: 'INVESTMENT', businessId: row.id, pageNum: 1, pageSize: 1 }).then((res) => {
    const rows = res.rows || []
    if (rows.length && rows[0].auditId) {
      getChangeDetails(rows[0].auditId).then((r) => {
        changeDetails.value = r.data || r.rows || []
      }).catch(() => {})
    }
  }).catch(() => {}).finally(() => { changeLoading.value = false })
}

// P5 T2: 附件管理
function loadAttachments(businessId) {
  if (!businessId) { attachments.value = []; return }
  listAttachment({ businessType: 'INVESTMENT', businessId, pageNum: 1, pageSize: 100 })
    .then((res) => { attachments.value = res.rows || [] })
    .catch(() => { attachments.value = [] })
}

// R-11 / D-5=B：附件下载改走鉴权端点 /citms/attachment/download/{id}
// 不再直接访问 /profile/** 静态映射（无鉴权），下载行为统一由后端双重校验（功能权限 + 数据权限）
function handleDownloadAttachment(row) {
  downloadAttachment(row.id).then((resp) => {
    const blob = resp.data
    // 业务异常时后端返回 JSON（blob.type 含 application/json），解析后提示，避免下载到错误页
    if (blob && blob.type && blob.type.indexOf('application/json') !== -1) {
      blob.text().then((text) => {
        try {
          const j = JSON.parse(text)
          ElMessage.error(j.msg || '附件下载失败')
        } catch (e) {
          ElMessage.error('附件下载失败')
        }
      })
      return
    }
    const url = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = row.fileName || 'attachment'
    document.body.appendChild(a)
    a.click()
    document.body.removeChild(a)
    window.URL.revokeObjectURL(url)
  }).catch(() => ElMessage.error('附件下载失败'))
}

function formatSize(bytes) {
  if (bytes == null || bytes === 0) return '0 B'
  const units = ['B', 'KB', 'MB', 'GB']
  let i = 0, n = bytes
  while (n >= 1024 && i < units.length - 1) { n /= 1024; i++ }
  return n.toFixed(i === 0 ? 0 : 1) + ' ' + units[i]
}

// R-11: 保存当前上传文件大小
let currentUploadSize = 0

function beforeUpload(file) {
  // P11-3/P2-7：前端口径与后端对齐为 10MB（原为 20MB，与服务端 MAX_FILE_SIZE 及
  // application.yml 的 multipart.max-file-size 不一致，用户会被后端在登记阶段拒绝）
  const isLt10M = file.size / 1024 / 1024 < 10
  if (!isLt10M) {
    ElMessage.warning('附件大小不能超过 10MB')
    return false
  }
  currentUploadSize = file.size
  uploading.value = true
  return true
}

function handleUploadSuccess(response) {
  uploading.value = false
  const res = response
  if (res && res.code === 0) {
    // 登记关联元数据（R-11: 传入真实 fileSize）
    addAttachment({
      businessType: 'INVESTMENT',
      businessId: form.id,
      fileName: res.originalFilename || res.newFileName,
      filePath: res.fileName,
      fileSize: currentUploadSize
    }).then(() => {
      ElMessage.success('附件上传成功')
      loadAttachments(form.id)
    }).catch(() => {})
  } else {
    ElMessage.error((res && res.msg) || '上传失败')
  }
}

function handleUploadError() {
  uploading.value = false
  ElMessage.error('附件上传失败')
}

function handleRemoveAttachment(row) {
  ElMessageBox.confirm(`确认删除附件「${row.fileName}」？`, '提示', { type: 'warning' })
    .then(() => removeAttachment(row.id))
    .then(() => { ElMessage.success('删除成功'); loadAttachments(form.id) })
    .catch(() => {})
}

// P11-2/P1-3：超限时后端返回 JSON，需转为提示而不是下载坏文件（见 utils/download.js）
function handleExport() {
  exportInvest(queryParams).then((resp) => saveBlobOrNotify(resp, '招商引资项目.xlsx'))
}

function handleTemplate() {
  importTemplate().then((resp) => {
    const blob = resp.data
    const url = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = '招商引资项目导入模板.xlsx'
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
  importInvest(file, false).then((resp) => {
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
.invest-report { display: flex; flex-direction: column; gap: 14px; }
.search-card :deep(.el-card__body) { padding: 16px 18px 0; }
.table-card__head { display: flex; align-items: center; justify-content: space-between; }
.table-card__title { font-weight: 600; font-size: 15px; }
.table-card__tools { display: flex; gap: 8px; }
.pager { margin-top: 14px; justify-content: flex-end; }
.attach-section { margin-top: 18px; padding-top: 14px; border-top: 1px solid var(--el-border-color-lighter); }
.attach-section__head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; }
.attach-section__title { font-weight: 600; font-size: 14px; }
.attach-section__title-wrap { display: flex; align-items: baseline; gap: 10px; }
.attach-section__hint { font-size: 12px; color: var(--c-text-secondary); }
</style>
