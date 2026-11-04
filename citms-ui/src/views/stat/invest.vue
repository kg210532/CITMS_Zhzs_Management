<template>
  <div class="app-container">
    <el-form :model="queryParams" ref="queryForm" :inline="true" v-show="showSearch" label-width="90px">
      <el-form-item label="年度" prop="year">
        <el-input-number v-model="queryParams.year" :min="2000" :max="2100" placeholder="默认 2026" style="width: 160px" />
      </el-form-item>
      <el-form-item label="企业类型" prop="enterpriseType">
        <el-select v-model="queryParams.enterpriseType" placeholder="全部" clearable style="width: 180px">
          <el-option label="国企" value="STATE_OWNED" />
          <el-option label="民营" value="PRIVATE" />
          <el-option label="外资" value="FOREIGN" />
          <el-option label="合资" value="JOINT" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">查询</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- KPI 卡片 -->
    <el-row :gutter="20" class="kpi-row">
      <el-col :span="5" class="kpi-card">
        <div class="kpi-label">项目数</div>
        <div class="kpi-value">{{ kpi.projectCount }}</div>
      </el-col>
      <el-col :span="5" class="kpi-card">
        <div class="kpi-label">投资总额(万)</div>
        <div class="kpi-value">{{ formatWan(kpi.totalInvestment) }}</div>
      </el-col>
      <el-col :span="5" class="kpi-card">
        <div class="kpi-label">到位总额(万)</div>
        <div class="kpi-value">{{ formatWan(kpi.totalReceived) }}</div>
      </el-col>
      <el-col :span="5" class="kpi-card">
        <div class="kpi-label">已付总额(万)</div>
        <div class="kpi-value">{{ formatWan(kpi.totalPaid) }}</div>
      </el-col>
      <el-col :span="4" class="kpi-card">
        <div class="kpi-label">完工数</div>
        <div class="kpi-value">{{ kpi.completedCount }}</div>
      </el-col>
    </el-row>

    <!-- 趋势图 -->
    <el-card class="chart-card">
      <div slot="header">
        <span>招商趋势（按月签约/到位金额，单位：万元）</span>
        <span class="chart-hint">注：sign_time 为 NULL 的 6 条归入"未知"，不参与月度分布</span>
      </div>
      <div ref="trendChart" id="investTrendChart" style="height: 360px;"></div>
    </el-card>

    <!-- 税务明细 -->
    <el-card class="table-card">
      <div slot="header">
        <span>税务明细（按企业汇总，单位：万元）</span>
      </div>
      <el-table :data="taxData" v-loading="loading" border>
        <el-table-column prop="enterpriseName" label="企业名称" min-width="200" />
        <el-table-column prop="taxAmount" label="税额(万)" width="120" align="right" :formatter="(row) => formatWan(row.taxAmount)" />
        <el-table-column prop="districtAmount" label="区级留成(万)" width="140" align="right" :formatter="(row) => formatWan(row.districtAmount)" />
      </el-table>
    </el-card>
  </div>
</template>

<script>
import { investKpi, investTrend, taxDetail } from '@/api/stat'
import { formatWan } from '@/utils/money'
import * as echarts from 'echarts/core'
import { LineChart } from 'echarts/charts'
import { TitleComponent, TooltipComponent, GridComponent, LegendComponent } from 'echarts/components'
import { SVGRenderer } from 'echarts/renderers'

echarts.use([LineChart, TitleComponent, TooltipComponent, GridComponent, LegendComponent, SVGRenderer])

export default {
  name: 'StatInvest',
  data() {
    return {
      loading: false,
      showSearch: true,
      kpi: {},
      taxData: [],
      queryParams: { year: 2026, enterpriseType: '' },
      trend: []
    }
  },
  created() {
    this.loadKpi()
    this.loadTrend()
    this.loadTax()
  },
  methods: {
    // R2 批次3 / P2-5（3-E）：金额统一千分位 + 2 位小数（PRD 6.1.4）
    formatWan,
    handleQuery() {
      this.loadKpi()
      this.loadTrend()
      this.loadTax()
    },
    resetQuery() {
      this.queryParams = { year: 2026, enterpriseType: '' }
      this.handleQuery()
    },
    loadKpi() {
      investKpi(this.queryParams).then(res => {
        this.kpi = res.data || {}
      })
    },
    loadTrend() {
      investTrend(this.queryParams).then(res => {
        this.trend = res.data || []
        this.renderTrendChart()
      })
    },
    loadTax() {
      taxDetail(this.queryParams).then(res => {
        this.taxData = res.data || []
      })
    },
    renderTrendChart() {
      const chart = echarts.init(document.getElementById('investTrendChart'), 'dark')
      const months = this.trend.map(d => d.month)
      const signAmounts = this.trend.map(d => d.signAmount || 0)
      const receivedAmounts = this.trend.map(d => d.receivedAmount || 0)
      chart.setOption({
        tooltip: { trigger: 'axis' },
        legend: { data: ['签约金额', '到位金额'], top: 0 },
        grid: { left: 50, right: 30, top: 50, bottom: 40 },
        xAxis: { type: 'category', boundaryGap: false, data: months },
        yAxis: { type: 'value', name: '万元' },
        series: [
          { name: '签约金额', type: 'line', smooth: true, data: signAmounts, itemStyle: { color: '#409EFF' } },
          { name: '到位金额', type: 'line', smooth: true, data: receivedAmounts, itemStyle: { color: '#67C23A' } }
        ]
      })
      window.addEventListener('resize', () => chart.resize())
    }
  }
}
</script>

<style scoped>
.kpi-row { margin-bottom: 20px; }
.kpi-card {
  background: #f5f7fa;
  border-radius: 6px;
  padding: 20px 0;
  text-align: center;
}
.kpi-label { font-size: 14px; color: #909399; margin-bottom: 8px; }
.kpi-value { font-size: 24px; font-weight: bold; color: #303133; }
.chart-card { margin-bottom: 20px; }
.chart-hint { font-size: 12px; color: #909399; }
</style>
