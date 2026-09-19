<template>
  <div class="notice-type">
    <el-card shadow="never" class="table-card">
      <template #header>
        <div class="table-card__head">
          <span class="table-card__title">公告类型管理</span>
          <div class="table-card__tools">
            <el-button v-if="canManage" type="primary" @click="handleAdd">新增类型</el-button>
          </div>
        </div>
      </template>

      <el-table :data="tableData" v-loading="loading" border stripe style="width:100%">
        <el-table-column type="index" label="#" width="50" align="center" />
        <el-table-column prop="dictLabel" label="类型名称" min-width="160" />
        <el-table-column prop="dictValue" label="类型编码" min-width="140" />
        <el-table-column prop="dictSort" label="排序" width="80" align="center" />
        <el-table-column label="默认" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="row.isDefault === 'Y' ? 'success' : 'info'" size="small">{{ row.isDefault === 'Y' ? '是' : '否' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === '0' ? 'success' : 'danger'" size="small">{{ row.status === '0' ? '正常' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
        <el-table-column label="操作" width="160" fixed="right" align="center">
          <template #default="{ row }">
            <el-button v-if="canManage" link type="primary" @click="handleEdit(row)">编辑</el-button>
            <el-button v-if="canManage" link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 新增/编辑弹窗 -->
    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="520px" @closed="resetForm" append-to-body>
      <el-form :model="form" ref="formRef" :rules="rules" label-width="90px">
        <el-form-item label="类型名称" prop="dictLabel">
          <el-input v-model="form.dictLabel" placeholder="如：通知公告" maxlength="20" />
        </el-form-item>
        <el-form-item label="类型编码" prop="dictValue">
          <el-input v-model="form.dictValue" :disabled="isEdit" placeholder="如：NOTICE（大写字母/数字）" maxlength="32" />
        </el-form-item>
        <el-form-item label="排序" prop="dictSort">
          <el-input-number v-model="form.dictSort" :min="0" :max="999" controls-position="right" style="width:100%" />
        </el-form-item>
        <el-form-item label="默认类型" prop="isDefault">
          <el-radio-group v-model="form.isDefault">
            <el-radio value="Y">是</el-radio>
            <el-radio value="N">否</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="选填" />
        </el-form-item>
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
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/store/user'
import { listNoticeType, addNoticeType, editNoticeType, removeNoticeType } from '@/api/notice'

const userStore = useUserStore()
const canManage = computed(() => userStore.hasPermi('citms:notice:type'))

const loading = ref(false)
const submitting = ref(false)
const tableData = ref([])
const dialogVisible = ref(false)
const dialogTitle = ref('新增类型')
const isEdit = ref(false)
const formRef = ref(null)

const defaultForm = () => ({
  dictCode: undefined, dictLabel: '', dictValue: '', dictSort: 99, isDefault: 'N', remark: ''
})
const form = reactive(defaultForm())
const rules = {
  dictLabel: [{ required: true, message: '类型名称不能为空', trigger: 'blur' }],
  dictValue: [
    { required: true, message: '类型编码不能为空', trigger: 'blur' },
    { pattern: /^[A-Z][A-Z0-9_]{1,31}$/, message: '编码须以大写字母开头，仅含大写字母/数字/下划线', trigger: 'blur' }
  ]
}

function getList() {
  loading.value = true
  listNoticeType().then((res) => {
    tableData.value = res.data || []
  }).finally(() => { loading.value = false })
}

function handleAdd() {
  isEdit.value = false
  dialogTitle.value = '新增类型'
  dialogVisible.value = true
}
function handleEdit(row) {
  isEdit.value = true
  dialogTitle.value = '编辑类型'
  Object.assign(form, defaultForm(), {
    dictCode: row.dictCode,
    dictLabel: row.dictLabel,
    dictValue: row.dictValue,
    dictSort: row.dictSort ?? 99,
    isDefault: row.isDefault || 'N',
    remark: row.remark || ''
  })
  dialogVisible.value = true
}
function resetForm() {
  Object.assign(form, defaultForm())
  formRef.value && formRef.value.clearValidate()
}
function submitForm() {
  formRef.value.validate((valid) => {
    if (!valid) return
    submitting.value = true
    const payload = { ...form }
    if (isEdit.value) delete payload.dictValue // 编码不可改
    const api = isEdit.value ? editNoticeType : addNoticeType
    api(payload).then(() => {
      ElMessage.success(isEdit.value ? '修改成功' : '新增成功')
      dialogVisible.value = false
      getList()
    }).finally(() => { submitting.value = false })
  })
}
function handleDelete(row) {
  ElMessageBox.confirm(`确认删除类型「${row.dictLabel}」？`, '提示', { type: 'warning' })
    .then(() => removeNoticeType(row.dictCode)).then(() => { ElMessage.success('删除成功'); getList() })
    .catch(() => {})
}

onMounted(() => getList())
</script>

<style scoped>
.notice-type { display: flex; flex-direction: column; gap: 14px; }
.table-card__head { display: flex; align-items: center; justify-content: space-between; }
.table-card__title { font-weight: 600; font-size: 15px; }
.table-card__tools { display: flex; gap: 8px; }
</style>
