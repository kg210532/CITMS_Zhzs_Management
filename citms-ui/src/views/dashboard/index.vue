<template>
  <div class="dashboard">
    <!-- 欢迎区（保留） -->
    <section class="dash-hero citms-card">
      <div class="dash-hero__text">
        <h2 class="dash-hero__title">欢迎使用 CitmsSystemManager</h2>
        <p class="dash-hero__sub">综合治税数据管理平台 · 统一汇聚招商、建设、土地、税务数据，支撑跨部门协同治理</p>
      </div>
      <div class="dash-hero__role">
        <el-tag type="primary" effect="dark" round>当前角色：{{ userStore.role.roleLabel }}</el-tag>
        <div class="dash-hero__user">{{ userStore.username }}</div>
      </div>
    </section>

    <!-- 企业类型筛选 -->
    <el-card class="filter-card">
      <el-form :inline="true" @submit.prevent>
        <el-form-item label="企业类型">
          <el-select v-model="filter.enterpriseType" placeholder="全部" clearable style="width: 180px" @change="reloadAll">
            <el-option label="国有企业" value="STATE_OWNED" />
            <el-option label="民营企业" value="PRIVATE" />
            <el-option label="外资企业" value="FOREIGN" />
            <el-option label="合资企业" value="JOINT" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button icon="Refresh" @click="resetFilter">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- KPI 卡片行 -->
    <el-row :gutter="16" v-loading="loading.kpi">
      <el-col :xs="12" :sm="12" :md="6" v-for="card in kpiCardList" :key="card.key">
        <div class="kpi-card citms-card" :style="{ borderTop: '3px solid ' + card.color }">
          <div class="kpi-card__head">
            <span class="kpi-card__title">{{ card.title }}</span>
            <el-icon :style="{ color: card.color }" :size="18"><component :is="card.icon" /></el-icon>
          </div>
          <div class="kpi-card__main">
            <div class="kpi-card__value">{{ card.value }}</div>
            <div class="kpi-card__unit">{{ card.unit }}</div>
          </div>
          <div class="kpi-card__sub" v-for="s in card.subs" :key="s.label">
            <span class="kpi-card__sub-label">{{ s.label }}</span>
            <span class="kpi-card__sub-value">{{ s.value }}{{ s.unit }}</span>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- 图表区 -->
    <el-row :gutter="16" v-loading="loading.charts">
      <el-col :xs="24" :md="8">
        <el-card class="chart-card">
          <template #header><span>招商行业分布</span></template>
          <div v-if="!chartsData.investIndustry || !chartsData.investIndustry.length" class="empty">暂无招商行业数据</div>
          <div v-show="chartsData.investIndustry && chartsData.investIndustry.length" ref="industryChart" class="chart-box"></div>
        </el-card>
      </el-col>
      <el-col :xs="24" :md="8">
        <el-card class="chart-card">
          <template #header><span>建设进度分布</span></template>
          <div v-if="!chartsData.constructProgress || !chartsData.constructProgress.length" class="empty">暂无建设进度数据</div>
          <div v-show="chartsData.constructProgress && chartsData.constructProgress.length" ref="progressChart" class="chart-box"></div>
        </el-card>
      </el-col>
      <el-col :xs="24" :md="8">
        <el-card class="chart-card">
          <template #header><span>土地用途结构</span></template>
          <div v-if="!chartsData.landUsage || !chartsData.landUsage.length" class="empty">暂无土地用途数据</div>
          <div v-show="chartsData.landUsage && chartsData.landUsage.length" ref="landUsageChart" class="chart-box"></div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 待办区：日历 + 待办列表 -->
    <el-row :gutter="16">
      <el-col :xs="24" :md="12" v-loading="loading.calendar">
        <el-card class="chart-card">
          <template #header><span>待办日历（审核待办日期分布）</span></template>
          <div v-if="!calendarData.length" class="empty">暂无待办日历数据</div>
          <div v-show="calendarData.length" ref="calendarChart" class="chart-box"></div>
        </el-card>
      </el-col>
      <el-col :xs="24" :md="12" v-loading="loading.todo">
        <el-card class="chart-card">
          <template #header><span>我的待办</span></template>
          <div class="todo-grid">
            <div class="todo-item">
              <div class="todo-item__num" :class="{ 'todo-item__num--warn': todo.pendingCount > 0 }">{{ todo.pendingCount }}</div>
              <div class="todo-item__label">待审核</div>
            </div>
            <div class="todo-item">
              <div class="todo-item__num">{{ todo.draftCount }}</div>
              <div class="todo-item__label">我的草稿（待更新）</div>
            </div>
            <div class="todo-item">
              <div class="todo-item__num" :class="{ 'todo-item__num--warn': todo.rejectedCount > 0 }">{{ todo.rejectedCount }}</div>
              <div class="todo-item__label">我被驳回（待更新）</div>
            </div>
          </div>
          <el-empty v-if="todo.pendingCount === 0 && todo.draftCount === 0 && todo.rejectedCount === 0" description="当前没有待办事项" :image-size="72" />
        </el-card>
      </el-col>
    </el-row>

    <!-- 模块入口（保留） -->
    <el-row :gutter="16" class="dash-modules">
      <el-col v-for="m in modules" :key="m.path" :xs="24" :sm="12" :md="8" :lg="6">
        <div class="module-card citms-card" @click="go(m.path)">
          <div class="module-card__icon" :style="{ background: m.bg }">
            <el-icon :size="24"><component :is="m.icon" /></el-icon>
          </div>
          <div class="module-card__body">
            <div class="module-card__name">{{ m.name }}</div>
            <div class="module-card__desc">{{ m.desc }}</div>
          </div>
          <el-icon class="module-card__arrow"><ArrowRight /></el-icon>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'
import { kpiCards, todoCount, todoCalendar, charts } from '@/api/home'
import { formatWan } from '@/utils/money'
import * as echarts from 'echarts/core'
import { BarChart, PieChart } from 'echarts/charts'
import { TitleComponent, TooltipComponent, GridComponent, LegendComponent } from 'echarts/components'
import { SVGRenderer } from 'echarts/renderers'

echarts.use([BarChart, PieChart, TitleComponent, TooltipComponent, GridComponent, LegendComponent, SVGRenderer])

const router = useRouter()
const userStore = useUserStore()

const filter = reactive({ enterpriseType: '' })
const loading = reactive({ kpi: false, charts: false, calendar: false, todo: false })

const kpiRaw = ref({})
const chartsData = ref({})
const calendarData = ref([])
const todo = reactive({ pendingCount: 0, draftCount: 0, rejectedCount: 0 })

// 图表挂载点
const industryChart = ref(null)
const progressChart = ref(null)
const landUsageChart = ref(null)
const calendarChart = ref(null)

const industryMap = {
  MANUFACTURING: '制造业', INFORMATION_TECH: '信息技术', BIOMEDICINE: '生物医药',
  NEW_ENERGY: '新能源', MODERN_SERVICE: '现代服务业', REAL_ESTATE: '房地产业', OTHER: '其他'
}
const landNatureMap = {
  PUBLIC: '公共设施用地', COMMERCIAL: '商业用地', INDUSTRIAL: '工业用地',
  RESIDENTIAL: '住宅用地', OTHER: '其他用地'
}

// KPI 卡片（4 张，金额万元）
// R2 批次3 / P2-5（3-E）：6 处金额统一走 utils/money.js 的 formatWan（千分位 + 2 位小数）
// R2 批次3 / P2-4（3-D）：土地「总面积」单位由 ㎡ 修正为 亩
//   依据：citms_land.land_area 的存储口径本就是「亩」（DDL 注释 + PRD 6.1.x），
//   HomeMapper.selectLandKpi 对 SUM(land_area) 不做换算 → 只改标签，不做换算。
const kpiCardList = computed(() => {
  const d = kpiRaw.value
  return [
    {
      key: 'invest', title: '招商', color: '#2563eb', icon: 'Coin',
      value: d.invest?.projectCount ?? 0, unit: '个项目',
      subs: [
        { label: '总投资', value: formatWan(d.invest?.totalInvestment), unit: ' 万' },
        { label: '到位资金', value: formatWan(d.invest?.totalReceived), unit: ' 万' }
      ]
    },
    {
      key: 'construct', title: '建设', color: '#059669', icon: 'OfficeBuilding',
      value: d.construct?.projectCount ?? 0, unit: '个项目',
      subs: [
        { label: '总投资', value: formatWan(d.construct?.totalInvestment), unit: ' 万' },
        { label: '已完工', value: d.construct?.completedCount ?? 0, unit: ' 个' }
      ]
    },
    {
      key: 'land', title: '土地', color: '#d97706', icon: 'MapLocation',
      value: d.land?.landCount ?? 0, unit: '宗',
      subs: [
        { label: '成交总额', value: formatWan(d.land?.totalTransactionPrice), unit: ' 万' },
        { label: '总面积', value: d.land?.totalArea ?? 0, unit: ' 亩' }
      ]
    },
    {
      key: 'tax', title: '税务', color: '#7c3aed', icon: 'Document',
      value: d.tax?.enterpriseCount ?? 0, unit: '家企业',
      subs: [
        { label: '税额合计', value: formatWan(d.tax?.totalTax), unit: ' 万' },
        { label: '区级额', value: formatWan(d.tax?.totalDistrict), unit: ' 万' }
      ]
    }
  ]
})

const modules = [
  { name: '信息上报', desc: '招商 / 建设 / 土地 / 税务', icon: 'EditPen', path: '/citms/invest/report', bg: '#eff4ff' },
  { name: '信息校对', desc: '数据质量校验', icon: 'Check', path: '/citms/invest/verify', bg: '#ecfdf5' },
  { name: '审核管理', desc: '审核流转与结论', icon: 'Stamp', path: '/citms/audit', bg: '#fef2f2' },
  { name: '数据中心', desc: '跨模块主数据', icon: 'Coin', path: '/citms/datacenter/invest', bg: '#fff7ed' },
  { name: '通知公告', desc: '政策与公示', icon: 'Bell', path: '/citms/notice', bg: '#faf5ff' },
  { name: '数据统计', desc: '招商 / 建设 / 土地分析', icon: 'TrendCharts', path: '/citms/stat/invest', bg: '#ecfeff' },
  { name: '系统管理', desc: '用户 / 角色 / 字典', icon: 'Setting', path: '/system/user', bg: '#f1f5f9' },
  { name: '操作日志', desc: '行为审计追溯', icon: 'Document', path: '/monitor/operlog', bg: '#f8fafc' }
]

function go(path) { router.push(path) }

function params() { return { enterpriseType: filter.enterpriseType || undefined } }

function loadKpi() {
  loading.kpi = true
  kpiCards(params()).then(res => { kpiRaw.value = res.data || {} }).finally(() => { loading.kpi = false })
}
function loadCharts() {
  loading.charts = true
  charts(params()).then(res => { chartsData.value = res.data || {}; nextTick(renderCharts) }).finally(() => { loading.charts = false })
}
function loadCalendar() {
  loading.calendar = true
  todoCalendar(params()).then(res => { calendarData.value = res.data || []; nextTick(renderCalendar) }).finally(() => { loading.calendar = false })
}
function loadTodo() {
  loading.todo = true
  todoCount(params()).then(res => {
    const d = res.data || {}
    todo.pendingCount = d.pendingCount || 0
    todo.draftCount = d.draftCount || 0
    todo.rejectedCount = d.rejectedCount || 0
  }).finally(() => { loading.todo = false })
}
function reloadAll() { loadKpi(); loadCharts() }
function resetFilter() { filter.enterpriseType = ''; reloadAll() }

const instances = {}

function renderCharts() {
  renderPie(industryChart, 'investIndustry', industryMap)
  renderBar(progressChart, 'constructProgress', d => d.range, d => d.count)
  renderPie(landUsageChart, 'landUsage', landNatureMap)
}
function renderCalendar() {
  if (!calendarChart.value) return
  if (instances.calendar) instances.calendar.dispose()
  instances.calendar = echarts.init(calendarChart.value, 'dark')
  const months = calendarData.value.map(d => d.month + '月')
  const counts = calendarData.value.map(d => d.count || 0)
  instances.calendar.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 40, right: 20, top: 30, bottom: 40 },
    xAxis: { type: 'category', data: months },
    yAxis: { type: 'value', minInterval: 1 },
    series: [{ type: 'bar', data: counts, itemStyle: { color: '#2563eb' }, barMaxWidth: 28 }]
  })
}

function renderPie(elRef, dataKey, map) {
  if (!elRef.value) return
  const key = elRef === industryChart ? 'industry' : 'landUsage'
  if (instances[key]) instances[key].dispose()
  const inst = echarts.init(elRef.value, 'dark')
  instances[key] = inst
  const rows = chartsData.value[dataKey] || []
  inst.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, type: 'scroll' },
    series: [{
      type: 'pie', radius: ['38%', '68%'], center: ['50%', '45%'],
      data: rows.map(r => ({ name: (map && map[r.category]) || r.category, value: r.count || 0 })),
      label: { formatter: '{b}\n{c}' }
    }]
  })
}
function renderBar(elRef, dataKey, nameFn, valueFn) {
  if (!elRef.value) return
  if (instances.progress) instances.progress.dispose()
  const inst = echarts.init(elRef.value, 'dark')
  instances.progress = inst
  const rows = chartsData.value[dataKey] || []
  inst.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 40, right: 20, top: 30, bottom: 40 },
    xAxis: { type: 'category', data: rows.map(nameFn) },
    yAxis: { type: 'value', minInterval: 1 },
    series: [{ type: 'bar', data: rows.map(valueFn), itemStyle: { color: '#059669' }, barMaxWidth: 40 }]
  })
}

function onResize() {
  Object.values(instances).forEach(c => c && c.resize())
}

onMounted(() => {
  loadKpi(); loadCharts(); loadCalendar(); loadTodo()
  window.addEventListener('resize', onResize)
})
onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  Object.values(instances).forEach(c => c && c.dispose())
})
</script>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.dash-hero {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 22px 26px;
  background: linear-gradient(120deg, #ffffff 60%, #eff4ff 100%);
}
.dash-hero__title { margin: 0 0 6px; font-size: 20px; font-weight: 700; color: var(--c-text); }
.dash-hero__sub { margin: 0; font-size: 13px; color: var(--c-text-secondary); max-width: 620px; line-height: 1.6; }
.dash-hero__role { text-align: right; }
.dash-hero__user { margin-top: 6px; font-size: 13px; color: var(--c-text-secondary); }
.filter-card { margin-bottom: 0; }
.kpi-card {
  padding: 16px 18px;
  border-radius: 10px;
  margin-bottom: 16px;
}
.kpi-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}
.kpi-card__title { font-size: 14px; font-weight: 600; color: var(--c-text-secondary); }
.kpi-card__main { display: flex; align-items: baseline; gap: 6px; }
.kpi-card__value { font-size: 30px; font-weight: 700; color: var(--c-text); line-height: 1.1; }
.kpi-card__unit { font-size: 13px; color: var(--c-text-secondary); }
.kpi-card__sub {
  display: flex;
  justify-content: space-between;
  margin-top: 8px;
  font-size: 12px;
  color: var(--c-text-secondary);
}
.kpi-card__sub-value { color: var(--c-text); font-weight: 600; }
.chart-card { margin-bottom: 16px; }
.chart-box { height: 300px; width: 100%; }
.empty {
  height: 300px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--c-text-secondary);
  font-size: 13px;
}
.todo-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
  margin-bottom: 8px;
}
.todo-item {
  text-align: center;
  padding: 16px 8px;
  border-radius: 10px;
  background: var(--c-primary-soft, #eff4ff);
}
.todo-item__num { font-size: 28px; font-weight: 700; color: var(--c-text); }
.todo-item__num--warn { color: #dc2626; }
.todo-item__label { margin-top: 6px; font-size: 12px; color: var(--c-text-secondary); }
.dash-modules { margin: 0 !important; }
.module-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px;
  margin-bottom: 16px;
  cursor: pointer;
  transition: transform 0.15s ease, box-shadow 0.15s ease;
  position: relative;
}
.module-card:hover { transform: translateY(-3px); box-shadow: var(--shadow); }
.module-card__icon {
  width: 46px; height: 46px; border-radius: 10px;
  display: flex; align-items: center; justify-content: center;
  color: var(--c-primary); flex: 0 0 auto;
}
.module-card__name { font-size: 15px; font-weight: 600; color: var(--c-text); }
.module-card__desc { font-size: 12px; color: var(--c-text-secondary); margin-top: 2px; }
.module-card__arrow { position: absolute; right: 14px; color: #cbd5e1; }
</style>
