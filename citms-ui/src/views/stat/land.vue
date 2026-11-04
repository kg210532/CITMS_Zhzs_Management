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
      <el-col :span="6" class="kpi-card">
        <div class="kpi-label">地块数</div>
        <div class="kpi-value">{{ kpi.landCount }}</div>
      </el-col>
      <el-col :span="6" class="kpi-card">
        <!-- R2 批次3 / P2-4（3-D）：面积单位由 ㎡ 修正为 亩（land_area 存储口径本就是亩） -->
        <div class="kpi-label">总面积(亩)</div>
        <div class="kpi-value">{{ kpi.totalArea }}</div>
      </el-col>
      <el-col :span="6" class="kpi-card">
        <div class="kpi-label">成交总额(万)</div>
        <div class="kpi-value">{{ formatWan(kpi.totalTransactionPrice) }}</div>
      </el-col>
      <el-col :span="6" class="kpi-card">
        <div class="kpi-label">已付(万)</div>
        <div class="kpi-value">{{ formatWan(kpi.totalPaid) }}</div>
      </el-col>
    </el-row>

    <!-- 趋势图 -->
    <el-card class="chart-card">
      <div slot="header">
        <span>土地趋势（面积/成交金额双序列，单位：亩/万元）</span>
        <span class="chart-hint">注：土地表无业务日期字段，用 report_time 取月</span>
      </div>
      <div ref="trendChart" id="landTrendChart" style="height: 360px;"></div>
    </el-card>

    <!-- 用途结构 -->
    <el-row :gutter="20">
      <el-col :span="12">
        <el-card>
          <div slot="header"><span>土地用途结构（land_nature）</span></div>
          <div ref="usageChart" id="landUsageChart" style="height: 280px;"></div>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card>
          <div slot="header"><span>供应方式分布（supply_method）</span></div>
          <el-table :data="landUsage.supplyMethod" border>
            <el-table-column prop="category" label="供应方式" min-width="120" />
            <el-table-column prop="count" label="地块数" width="120" align="right" />
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script>
import { landKpi, landTrend, landUsage } from '@/api/stat'
import { formatWan } from '@/utils/money'
import * as echarts from 'echarts/core'
import { BarChart, PieChart } from 'echarts/charts'
import { TitleComponent, TooltipComponent, GridComponent, LegendComponent } from 'echarts/components'
import { SVGRenderer } from 'echarts/renderers'

echarts.use([BarChart, PieChart, TitleComponent, TooltipComponent, GridComponent, LegendComponent, SVGRenderer])

export default {
  name: 'StatLand',
  data() {
    return {
      loading: false,
      showSearch: true,
      kpi: {},
      landUsage: {},
      queryParams: { year: 2026, enterpriseType: '' },
      trend: []
    }
  },
  created() {
    this.loadKpi()
    this.loadTrend()
    this.loadUsage()
  },
  methods: {
    // R2 批次3 / P2-5（3-E）：金额统一千分位 + 2 位小数（PRD 6.1.4）
    formatWan,
    handleQuery() {
      this.loadKpi()
      this.loadTrend()
      this.loadUsage()
    },
    resetQuery() {
      this.queryParams = { year: 2026, enterpriseType: '' }
      this.handleQuery()
    },
    loadKpi() {
      landKpi(this.queryParams).then(res => {
        this.kpi = res.data || {}
      })
    },
    loadTrend() {
      landTrend(this.queryParams).then(res => {
        this.trend = res.data || []
        this.renderTrendChart()
      })
    },
    loadUsage() {
      landUsage(this.queryParams).then(res => {
        this.landUsage = res.data || {}
        this.renderUsageChart(this.landUsage.landNature || [])
      })
    },
    renderTrendChart() {
      const chart = echarts.init(document.getElementById('landTrendChart'), 'dark')
      const months = this.trend.map(d => d.month)
      const areas = this.trend.map(d => d.area || 0)
      const amounts = this.trend.map(d => d.amount || 0)
      chart.setOption({
        tooltip: { trigger: 'axis' },
        legend: { data: ['面积(亩)', '成交金额(万)'], top: 0 },
        grid: { left: 50, right: 50, top: 50, bottom: 40 },
        xAxis: { type: 'category', boundaryGap: false, data: months },
        yAxis: [
          { type: 'value', name: '面积(亩)' },
          { type: 'value', name: '金额(万)' }
        ],
        series: [
          { name: '面积(亩)', type: 'line', smooth: true, data: areas, itemStyle: { color: '#409EFF' }, yAxisIndex: 0 },
          { name: '成交金额(万)', type: 'line', smooth: true, data: amounts, itemStyle: { color: '#E6A23C' }, yAxisIndex: 1 }
        ]
      })
      window.addEventListener('resize', () => chart.resize())
    },
    renderUsageChart(data) {
      const chart = echarts.init(document.getElementById('landUsageChart'), 'dark')
      const categories = data.map(d => d.category || '未知')
      const counts = data.map(d => d.count || 0)
      chart.setOption({
        tooltip: { trigger: 'item' },
        legend: { orient: 'vertical', left: 'left', top: 0 },
        series: [
          {
            name: '用途',
            type: 'pie',
            radius: '55%',
            center: ['50%', '60%'],
            data: data.map((d, i) => ({ name: categories[i], value: counts[i] }))
          }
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
