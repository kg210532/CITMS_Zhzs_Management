import request from '@/utils/request'

// 招商 KPI
export function investKpi(query) {
  return request({
    url: '/citms/stat/investKpi',
    method: 'get',
    params: query
  })
}

// 招商趋势（按月签约/到位双序列）
export function investTrend(query) {
  return request({
    url: '/citms/stat/investTrend',
    method: 'get',
    params: query
  })
}

// 税务明细（按企业汇总）
export function taxDetail(query) {
  return request({
    url: '/citms/stat/taxDetail',
    method: 'get',
    params: query
  })
}

// 建设 KPI
export function constructKpi(query) {
  return request({
    url: '/citms/stat/constructKpi',
    method: 'get',
    params: query
  })
}

// 建设进度分布（含 project_status 兜底）
export function constructProgress(query) {
  return request({
    url: '/citms/stat/constructProgress',
    method: 'get',
    params: query
  })
}

// 行业分析（桥接招商表行业）
export function industryAnalysis(query) {
  return request({
    url: '/citms/stat/industryAnalysis',
    method: 'get',
    params: query
  })
}

// 土地 KPI
export function landKpi(query) {
  return request({
    url: '/citms/stat/landKpi',
    method: 'get',
    params: query
  })
}

// 土地趋势（面积/金额双序列）
export function landTrend(query) {
  return request({
    url: '/citms/stat/landTrend',
    method: 'get',
    params: query
  })
}

// 土地用途结构（land_nature + supply_method）
export function landUsage(query) {
  return request({
    url: '/citms/stat/landUsage',
    method: 'get',
    params: query
  })
}
