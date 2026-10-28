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
    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="880px" @closed="resetForm" append-to-body>
      <el-form :model="form" ref="formRef" :rules="rules" label-width="120px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="业务类型" prop="businessType">
              <el-select v-model="form.businessType" placeholder="请选择" style="width:100%" @change="onBusinessTypeChange">
                <el-option v-for="d in citms_business_type" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="申请类型" prop="applyType">
              <!-- P11-1b：表单只给 UPDATE；查询筛选（上方）仍用完整字典以兼容历史 ADD 单据 -->
              <el-select v-model="form.applyType" placeholder="请选择" style="width:100%">
                <el-option v-for="d in formApplyTypes" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="业务ID" prop="businessId">
              <el-input v-model.number="form.businessId" type="number" placeholder="变更类请填主表内部主键" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="申请原因" prop="applyReason">
              <el-input v-model="form.applyReason" type="textarea" :rows="2" placeholder="请输入申请原因" />
            </el-form-item>
          </el-col>

          <!-- P4：按业务类型动态渲染「逐字段新值」，作为 diff 与审核通过写回的数据源 -->
          <el-col :span="24">
            <el-divider content-position="left">变更字段（新值）</el-divider>
          </el-col>
          <el-col v-if="!fieldOptions.length" :span="24">
            <el-alert type="info" :closable="false" show-icon
              title="请先选择业务类型。若该类型未登记可审核字段，则只需填写下方「变更明细」文字说明。" />
          </el-col>
          <template v-for="f in fieldOptions" :key="f.name">
            <el-col :span="12">
              <el-form-item :label="f.label">
                <el-select v-if="f.dictType" v-model="proposedValues[f.name]"
                  :placeholder="'请选择' + f.label" clearable style="width:100%">
                  <el-option v-for="d in (dictMap[f.dictType] || [])" :key="d.dictValue"
                    :label="d.dictLabel" :value="d.dictValue" />
                </el-select>
                <el-select v-else-if="f.type === 'BOOLEAN'" v-model="proposedValues[f.name]"
                  placeholder="请选择" clearable style="width:100%">
                  <el-option label="是" value="1" />
                  <el-option label="否" value="0" />
                </el-select>
                <el-input v-else v-model="proposedValues[f.name]"
                  :placeholder="'请输入' + f.label" clearable />
              </el-form-item>
            </el-col>
          </template>

          <el-col :span="24">
            <el-form-item label="变更明细" prop="changeDetail">
              <el-input v-model="form.changeDetail" type="textarea" :rows="3"
                placeholder="补充说明（可选）；上方字段级新值会自动生成前后对比" />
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

    <!-- 明细弹窗（P4：接入 ChangeCompare 前后对比） -->
    <el-dialog title="审核记录明细" v-model="detailVisible" width="860px" append-to-body>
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

      <el-divider content-position="left">变更前后对比</el-divider>
      <change-compare :changes="detailChanges" :field-meta="detailFieldMeta" />
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useDict } from '@/composables/useDict'
import ChangeCompare from '@/components/ChangeCompare.vue'
import {
  listAudit, getAudit, addAudit, editAudit, removeAudit,
  submitAudit, passAudit, rejectAudit, exportAudit,
  getAuditFields, getChangeDetails
} from '@/api/audit'
import { getDictByType } from '@/api/dict'

const { citms_business_type, citms_apply_type, citms_audit_status, citms_audit_result } =
  useDict('citms_business_type', 'citms_apply_type', 'citms_audit_status', 'citms_audit_result')

// P11-1b 决策（docs/P11-1b_ADD入口处置_DECISION.md）：
// ADD（新增）类申请审核通过后不会写回业务主表 —— 落表能力未实现（缺编号规则/必填字段口径），
// 故「新增/编辑申请」表单只保留 UPDATE，服务端同步拒绝非 UPDATE（前端隐藏只是体验，真正拦在 Service）。
// 注意：上方查询筛选仍用完整字典 citms_apply_type，否则历史 ADD 单据筛不出来。
const formApplyTypes = computed(() => (citms_apply_type.value || []).filter((d) => d.value === 'UPDATE'))

const loading = ref(false)
const submitting = ref(false)
const tableData = ref([])
const total = ref(0)
const queryParams = reactive({ pageNum: 1, pageSize: 10, businessType: '', applyType: '', status: '' })

const dialogVisible = ref(false)
const dialogTitle = ref('新增申请')
const isEdit = ref(false)
const formRef = ref(null)

// P4：某业务类型下可参与审核比对的字段元信息；proposedValues 为「字段名 -> 新值」
const fieldOptions = ref([])
const proposedValues = reactive({})
const dictMap = reactive({})

const defaultForm = () => ({
  id: undefined,
  businessType: 'TAX',
  // P4 写回聚焦 UPDATE（"主表通过前不变、通过后才变"的核心场景）；ADD 仅记录明细、不自动建主表行
  applyType: 'UPDATE',
  businessId: undefined,
  applyReason: '',
  changeDetail: '',
  proposedData: ''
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
const detailChanges = ref([])
const detailFieldMeta = ref({})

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

/** 加载某业务类型可参与审核比对的字段，并按需加载其字典选项 */
function loadFields(businessType) {
  if (!businessType) {
    fieldOptions.value = []
    return
  }
  getAuditFields(businessType).then((res) => {
    fieldOptions.value = res.data || []
    const types = []
    fieldOptions.value.forEach((f) => {
      if (f.dictType && types.indexOf(f.dictType) === -1) types.push(f.dictType)
    })
    types.forEach((t) => {
      if (!dictMap[t]) loadDict(t)
    })
  })
}

function loadDict(dictType) {
  getDictByType(dictType).then((res) => {
    dictMap[dictType] = res.data || []
  })
}

/** 切换业务类型：清空已填新值（不同业务字段不同，旧值无意义） */
function onBusinessTypeChange(val) {
  Object.keys(proposedValues).forEach((k) => { delete proposedValues[k] })
  loadFields(val)
}

/** 把后端 proposed_data(JSON 字符串) 还原为表单对象 */
function applyProposedData(json) {
  Object.keys(proposedValues).forEach((k) => { delete proposedValues[k] })
  if (!json) return
  try {
    const obj = JSON.parse(json)
    if (obj && typeof obj === 'object') {
      Object.keys(obj).forEach((k) => { proposedValues[k] = obj[k] })
    }
  } catch (e) {
    // 非法 JSON：忽略，按空处理
  }
}

function handleAdd() {
  isEdit.value = false
  dialogTitle.value = '新增申请'
  Object.keys(proposedValues).forEach((k) => { delete proposedValues[k] })
  dialogVisible.value = true
}

function handleEdit(row) {
  isEdit.value = true
  dialogTitle.value = '编辑申请'
  getAudit(row.id).then((res) => {
    Object.assign(form, defaultForm(), res.data || {})
    applyProposedData((res.data && res.data.proposedData) || '')
    loadFields(form.businessType)
    dialogVisible.value = true
  })
}

function resetForm() {
  Object.assign(form, defaultForm())
  fieldOptions.value = []
  Object.keys(proposedValues).forEach((k) => { delete proposedValues[k] })
  formRef.value && formRef.value.clearValidate()
}

function submitForm() {
  formRef.value.validate((valid) => {
    if (!valid) return
    submitting.value = true
    // 只提交非空新值，减少无意义的 diff 噪声
    const pd = {}
    Object.keys(proposedValues).forEach((k) => {
      const v = proposedValues[k]
      if (v !== '' && v !== null && v !== undefined) pd[k] = v
    })
    const payload = Object.assign({}, form, {
      proposedData: Object.keys(pd).length ? JSON.stringify(pd) : ''
    })
    const api = isEdit.value ? editAudit : addAudit
    api(payload).then(() => {
      ElMessage.success(isEdit.value ? '修改成功' : '新增成功')
      dialogVisible.value = false
      getList()
    }).finally(() => { submitting.value = false })
  })
}

function handleDetail(row) {
  getAudit(row.id).then((res) => {
    Object.assign(detail, res.data || {})
    detailChanges.value = []
    detailFieldMeta.value = {}
    detailVisible.value = true
    if (detail.auditId) {
      getChangeDetails(detail.auditId).then((r) => { detailChanges.value = r.data || [] })
    }
    if (detail.businessType) {
      loadDetailFieldMeta(detail.businessType)
    }
  })
}

function loadDetailFieldMeta(businessType) {
  getAuditFields(businessType).then((res) => {
    const map = {}
    ;(res.data || []).forEach((f) => {
      map[f.name] = { label: f.label, dictType: f.dictType, type: f.type }
    })
    detailFieldMeta.value = map
  })
}

function handleSubmit(row) {
  ElMessageBox.confirm(`确认提交审核申请「${row.auditId}」？提交后进入待审核状态，并生成前后对比。`, '提示', { type: 'warning' })
    .then(() => submitAudit(row.id)).then(() => { ElMessage.success('已提交，等待审核'); getList() })
    .catch(() => {})
}
function handlePass(row) {
  ElMessageBox.confirm(`确认审核通过「${row.auditId}」？通过后变更将写回业务主表。`, '提示', { type: 'warning' })
    .then(() => passAudit(row.id)).then(() => { ElMessage.success('已通过，变更已写回主表'); getList() })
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
