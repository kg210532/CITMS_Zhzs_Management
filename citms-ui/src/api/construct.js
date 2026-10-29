import request from '@/utils/request'
import axios from 'axios'
import { API_BASE } from '@/config/constants'

const BASE = '/citms/construct'

// 列表（分页 + 数据权限）
export function listConstruct(query) {
  return request({ url: BASE + '/list', method: 'get', params: query })
}

// 详情
export function getConstruct(id) {
  return request({ url: BASE + '/' + id, method: 'get' })
}

// 新增
export function addConstruct(data) {
  return request({ url: BASE + '/add', method: 'post', data })
}

// 编辑
export function editConstruct(data) {
  return request({ url: BASE + '/edit', method: 'post', data })
}

// 删除（逻辑删除，ids 逗号分隔）
export function removeConstruct(ids) {
  return request({ url: BASE + '/remove', method: 'post', data: { ids } })
}

// 导出（返回 blob，调用方自行下载）
export function exportConstruct(query) {
  return request({ url: BASE + '/export', method: 'post', data: query, responseType: 'blob', timeout: 120000 })
}

// 下载导入模板（返回 blob）
export function importTemplate() {
  return request({ url: BASE + '/importTemplate', method: 'get', responseType: 'blob' })
}

// P6-2 从招商项目带入（返回预填 DTO，不落库）
export function bringFromInvest(investId) {
  return request({ url: BASE + '/bringFromInvest/' + investId, method: 'get' })
}

// 导入（multipart/form-data）
export function importConstruct(file, updateSupport = false) {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('updateSupport', updateSupport)
  return axios({
    baseURL: API_BASE,
    url: BASE + '/importData',
    method: 'post',
    data: formData,
    withCredentials: true
  })
}
