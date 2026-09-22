import request from '@/utils/request'

const BASE = '/citms/home'

// 首页 KPI 卡片（招商/建设/土地/税务，按企业类型筛选，5 分钟缓存）
export function kpiCards(query) {
  return request({ url: BASE + '/kpiCards', method: 'get', params: query })
}

// 待办计数：待审核 + 待更新（我的草稿 + 我被驳回）
export function todoCount(query) {
  return request({ url: BASE + '/todoCount', method: 'get', params: query })
}

// 待办日历：审核待办日期分布（1-12 月骨架）
export function todoCalendar(query) {
  return request({ url: BASE + '/todoCalendar', method: 'get', params: query })
}

// 首页图表数据（招商行业 / 建设进度 / 土地用途）
export function charts(query) {
  return request({ url: BASE + '/charts', method: 'get', params: query })
}
