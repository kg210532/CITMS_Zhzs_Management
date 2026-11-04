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
        <div class="kpi-label">项目数</div>
        <div class="kpi-value">{{ kpi.projectCount }}</div>
      </el-col>
      <el-col :span="6" class="kpi-card">
        <div class="kpi-label">总投资(万)</div>
        <div class="kpi-value">{{ formatWan(kpi.totalInvestment) }}</div>
      </el-col>
      <el-col :span="6" class="kpi-card">
        <div class="kpi-label">已付(万)</div>
        <div class="kpi-value">{{ formatWan(kpi.totalPaid) }}</div>
      </el-col>
      <el-col :span="6" class="kpi-card">
        <div class="kpi-label">完工数</div>
        <div class="kpi-value">{{ kpi.completedCount }}</div>
      </el-col>
    </el-row>

    <!-- 进度提示 -->
    <el-alert
      v-if="progress.emptyHint"
      :title="progress.emptyHint"
      type="warning"
      :closable="false"
      show-icon
      class="empty-alert"
    />

    <!-- 行业分析图 -->
    <el-card class="chart-card">
      <div slot="header">
        <span>行业分布（建设表 industry_type 全空，桥接招商表行业）</span>
      </div>
      <div ref="industryChart" id="constructIndustryChart" style="height: 360px;"></div>
    </el-card>

    <!-- 进度分布 + status 兜底 -->
    <el-row :gutter="20">
      <el-col :span="12">
        <el-card>
          <div slot="header"><span>进度分布（progress_percent 区间）</span></div>
          <el-table :data="progress.progress" border>
            <el-table-column prop="range" label="进度区间" width="120" />
            <el-table-column prop="count" label="项目数" width="120" />
          </el-table>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card>
          <div slot="header"><span>项目状态分布（兜底展示）</span></div>
          <el-table :data="progress.statusDistribution" border>
            <el-table-column prop="status" label="状态" min-width="120" />
            <el-table-column prop="count" label="项目数" width="120" align="right" />
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script>
import { constructKpi, constructProgress, industryAnalysis } from '@/api/stat'
import { formatWan } from '@/utils/money'
import * as echarts from 'echarts/core'
import { BarChart } from 'echarts/charts'
import { TitleComponent, TooltipComponent, GridComponent, LegendComponent } from 'echarts/components'
import { SVGRenderer } from 'echarts/renderers'

echarts.use([BarChart, TitleComponent, TooltipComponent, GridComponent, LegendComponent, SVGRenderer])

export default {
  name: 'StatConstruct',
  data() {
    return {
      loading: false,
      showSearch: true,
      kpi: {},
      progress: {},
      queryParams: { year: 2026, enterpriseType: '' }
    }
  },
  created() {
    this.loadKpi()
    this.loadProgress()
    this.loadIndustry()
  },
  methods: {
    // R2 批次3 / P2-5（3-E）：金额统一千分位 + 2 位小数（PRD 6.1.4）
    formatWan,
    handleQuery() {
      this.loadKpi()
      this.loadProgress()
      this.loadIndustry()
    },
    resetQuery() {
      this.queryParams = { year: 2026, enterpriseType: '' }
      this.handleQuery()
    },
    loadKpi() {
      constructKpi(this.queryParams).then(res => {
        this.kpi = res.data || {}
      })
    },
    loadProgress() {
      constructProgress(this.queryParams).then(res => {
        this.progress = res.data || {}
      })
    },
    loadIndustry() {
      industryAnalysis(this.queryParams).then(res => {
        this.renderIndustryChart(res.data || [])
      })
    },
    renderIndustryChart(data) {
      const chart = echarts.init(document.getElementById('constructIndustryChart'), 'dark')
      const industries = data.map(d => d.industry || '未知')
      const counts = data.map(d => d.count || 0)
      chart.setOption({
        tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
        legend: { data: ['项目数'], top: 0 },
        grid: { left: 50, right: 30, top: 50, bottom: 60 },
        xAxis: { type: 'category', data: industries },
        yAxis: { type: 'value', name: '项目数' },
        series: [
          { name: '项目数', type: 'bar', data: counts, itemStyle: { color: '#409EFF' }, label: { show: true, position: 'top' } }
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
.empty-alert { margin-bottom: 20px; }
</style>
