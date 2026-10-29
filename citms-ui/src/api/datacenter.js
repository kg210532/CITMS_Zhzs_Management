import request from '@/utils/request'
import axios from 'axios'
import { API_BASE } from '@/config/constants'

const BASE = '/citms/datacenter'

// 列表（分页 + 数据权限）
export function listInvest(query) { return request({ url: BASE + '/invest/list', method: 'get', params: query }) }
export function listConstruct(query) { return request({ url: BASE + '/construct/list', method: 'get', params: query }) }
export function listLand(query) { return request({ url: BASE + '/land/list', method: 'get', params: query }) }

// 详情
export function getInvest(id) { return request({ url: BASE + '/invest/' + id, method: 'get' }) }
export function getConstruct(id) { return request({ url: BASE + '/construct/' + id, method: 'get' }) }
export function getLand(id) { return request({ url: BASE + '/land/' + id, method: 'get' }) }

// 导出（返回 blob，调用方自行下载）
function exportBiz(bizType, query) {
  return request({ url: BASE + '/' + bizType + '/export', method: 'post', data: query, responseType: 'blob', timeout: 120000 })
}

// 招商数据中心导出
export function exportInvestData(query) { return exportBiz('invest', query) }
// 建设数据中心导出
export function exportConstructData(query) { return exportBiz('construct', query) }
// 土地数据中心导出
export function exportLandData(query) { return exportBiz('land', query) }
