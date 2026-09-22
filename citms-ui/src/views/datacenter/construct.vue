<template>
  <div class="datacenter-construct">
    <!-- 搜索栏 -->
    <el-card shadow="never" class="search-card">
      <el-form :model="queryParams" :inline="true" label-width="80px">
        <el-form-item label="项目名称">
          <el-input v-model="queryParams.projectName" placeholder="请输入" clearable style="width:160px" />
        </el-form-item>
        <el-form-item label="项目编号">
          <el-input v-model="queryParams.projectCode" placeholder="JS..." clearable style="width:150px" />
        </el-form-item>
        <el-form-item label="建设单位">
          <el-input v-model="queryParams.constructionUnit" placeholder="请输入" clearable style="width:150px" />
        </el-form-item>
        <el-form-item label="行业类型">
          <el-select v-model="queryParams.industryType" placeholder="全部" clearable style="width:130px">
            <el-option v-for="d in citms_industry" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="项目状态">
          <el-select v-model="queryParams.projectStatus" placeholder="全部" clearable style="width:130px">
            <el-option v-for="d in citms_con_status" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="审核状态">
          <el-select v-model="queryParams.auditStatus" placeholder="全部" clearable style="width:130px">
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
          <span class="table-card__title">建设数据中心</span>
          <div class="table-card__tools">
            <el-button type="success" @click="handleExport">导出 Excel</el-button>
          </div>
        </div>
      </template>

      <el-table :data="tableData" v-loading="loading" border stripe style="width:100%">
        <el-table-column type="index" label="#" width="50" align="center" />
        <el-table-column prop="projectName" label="项目名称" min-width="150" show-overflow-tooltip />
        <el-table-column prop="projectCode" label="项目编号" width="140" />
        <el-table-column prop="investProjectName" label="所属招商父项" min-width="150" show-overflow-tooltip />
        <el-table-column prop="constructionUnit" label="建设单位" min-width="130" show-overflow-tooltip />
        <el-table-column prop="totalInvestment" label="项目总投资(万元)" width="120" align="right" />
        <el-table-column prop="receivedAmount" label="已收(万元)" width="100" align="right" />
        <el-table-column prop="paidAmount" label="已付(万元)" width="100" align="right" />
        <el-table-column prop="generalContractor" label="总承包单位" min-width="130" show-overflow-tooltip />
        <el-table-column prop="progressPercent" label="进度(%)" width="90" align="right" />
        <el-table-column prop="projectStatus" label="项目状态" width="100">
          <template #default="{ row }"><dict-tag type="citms_con_status" :value="row.projectStatus" /></template>
        </el-table-column>
        <el-table-column prop="auditStatus" label="审核状态" width="100">
          <template #default="{ row }"><dict-tag type="citms_audit_status" :value="row.auditStatus" /></template>
        </el-table-column>
        <el-table-column prop="reportTime" label="上报时间" width="170" />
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
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useDict } from '@/composables/useDict'
import { listConstruct, exportConstructData } from '@/api/datacenter'

const { citms_industry, citms_con_status, citms_audit_status } = useDict(
  'citms_industry', 'citms_con_status', 'citms_audit_status'
)

const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const queryParams = reactive({
  pageNum: 1, pageSize: 10, projectName: '', projectCode: '', constructionUnit: '',
  industryType: '', projectStatus: '', auditStatus: ''
})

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
  Object.assign(queryParams, {
    pageNum: 1, projectName: '', projectCode: '', constructionUnit: '',
    industryType: '', projectStatus: '', auditStatus: ''
  })
  getList()
}

function handleExport() {
  exportConstructData(queryParams).then((resp) => {
    const blob = resp.data
    const cd = resp.headers && resp.headers['content-disposition']
    let filename = '建设数据中心.xlsx'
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

onMounted(() => getList())
</script>

<style scoped>
.datacenter-construct { display: flex; flex-direction: column; gap: 14px; }
.search-card :deep(.el-card__body) { padding: 16px 18px 0; }
.table-card__head { display: flex; align-items: center; justify-content: space-between; }
.table-card__title { font-weight: 600; font-size: 15px; }
.table-card__tools { display: flex; gap: 8px; }
.pager { margin-top: 14px; justify-content: flex-end; }
</style>
