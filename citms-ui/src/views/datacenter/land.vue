<template>
  <div class="datacenter-land">
    <!-- 搜索栏 -->
    <el-card shadow="never" class="search-card">
      <el-form :model="queryParams" :inline="true" label-width="80px">
        <el-form-item label="地块名称">
          <el-input v-model="queryParams.plotName" placeholder="请输入" clearable style="width:160px" />
        </el-form-item>
        <el-form-item label="地块编号">
          <el-input v-model="queryParams.plotNumber" placeholder="TD..." clearable style="width:150px" />
        </el-form-item>
        <el-form-item label="受让单位">
          <el-input v-model="queryParams.transferee" placeholder="请输入" clearable style="width:150px" />
        </el-form-item>
        <el-form-item label="地块性质">
          <el-select v-model="queryParams.landNature" placeholder="全部" clearable style="width:130px">
            <el-option v-for="d in citms_land_nature" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="供地方式">
          <el-select v-model="queryParams.supplyMethod" placeholder="全部" clearable style="width:130px">
            <el-option v-for="d in citms_supply_method" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="出让状态">
          <el-select v-model="queryParams.transferStatus" placeholder="全部" clearable style="width:130px">
            <el-option v-for="d in citms_land_transfer_status" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="付款状态">
          <el-select v-model="queryParams.paymentStatus" placeholder="全部" clearable style="width:130px">
            <el-option v-for="d in citms_payment_status" :key="d.value" :label="d.label" :value="d.value" />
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
          <span class="table-card__title">土地数据中心</span>
          <div class="table-card__tools">
            <el-button type="success" @click="handleExport">导出 Excel</el-button>
          </div>
        </div>
      </template>

      <el-table :data="tableData" v-loading="loading" border stripe style="width:100%">
        <el-table-column type="index" label="#" width="50" align="center" />
        <el-table-column prop="plotName" label="地块名称" min-width="150" show-overflow-tooltip />
        <el-table-column prop="plotNumber" label="地块编号" width="150" />
        <el-table-column prop="landNature" label="地块性质" width="110">
          <template #default="{ row }"><dict-tag type="citms_land_nature" :value="row.landNature" /></template>
        </el-table-column>
        <el-table-column prop="supplyMethod" label="供地方式" width="100">
          <template #default="{ row }"><dict-tag type="citms_supply_method" :value="row.supplyMethod" /></template>
        </el-table-column>
        <el-table-column prop="landLocation" label="土地位置" min-width="140" show-overflow-tooltip />
        <el-table-column prop="landArea" label="面积(亩)" width="100" align="right" />
        <el-table-column prop="transferee" label="受让单位" min-width="140" show-overflow-tooltip />
        <el-table-column prop="transactionPrice" label="出让总额(万元)" width="120" align="right" />
        <el-table-column prop="paidAmount" label="已缴(万元)" width="100" align="right" />
        <el-table-column prop="transferStatus" label="出让状态" width="100">
          <template #default="{ row }"><dict-tag type="citms_land_transfer_status" :value="row.transferStatus" /></template>
        </el-table-column>
        <el-table-column prop="paymentStatus" label="付款状态" width="100">
          <template #default="{ row }"><dict-tag type="citms_payment_status" :value="row.paymentStatus" /></template>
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
import { listLand, exportLandData } from '@/api/datacenter'

const { citms_land_nature, citms_supply_method, citms_land_transfer_status, citms_payment_status, citms_audit_status } = useDict(
  'citms_land_nature', 'citms_supply_method', 'citms_land_transfer_status', 'citms_payment_status', 'citms_audit_status'
)

const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const queryParams = reactive({
  pageNum: 1, pageSize: 10, plotName: '', plotNumber: '', transferee: '', landNature: '',
  supplyMethod: '', transferStatus: '', paymentStatus: '', auditStatus: ''
})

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
  Object.assign(queryParams, {
    pageNum: 1, plotName: '', plotNumber: '', transferee: '', landNature: '',
    supplyMethod: '', transferStatus: '', paymentStatus: '', auditStatus: ''
  })
  getList()
}

function handleExport() {
  exportLandData(queryParams).then((resp) => {
    const blob = resp.data
    const cd = resp.headers && resp.headers['content-disposition']
    let filename = '土地数据中心.xlsx'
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
.datacenter-land { display: flex; flex-direction: column; gap: 14px; }
.search-card :deep(.el-card__body) { padding: 16px 18px 0; }
.table-card__head { display: flex; align-items: center; justify-content: space-between; }
.table-card__title { font-weight: 600; font-size: 15px; }
.table-card__tools { display: flex; gap: 8px; }
.pager { margin-top: 14px; justify-content: flex-end; }
</style>
