import request from '@/utils/request'
import axios from 'axios'
import { API_BASE } from '@/config/constants'

const BASE = '/citms/notice'

// 列表（分页 + 数据权限）
export function listNotice(query) {
  return request({ url: BASE + '/list', method: 'get', params: query })
}

// 详情
export function getNotice(id) {
  return request({ url: BASE + '/' + id, method: 'get' })
}

// 新增
export function addNotice(data) {
  return request({ url: BASE + '/add', method: 'post', data })
}

// 编辑
export function editNotice(data) {
  return request({ url: BASE + '/edit', method: 'post', data })
}

// 删除（逻辑删除，ids 逗号分隔）
export function removeNotice(ids) {
  return request({ url: BASE + '/remove', method: 'post', data: { ids } })
}

// 发布
export function publishNotice(id) {
  return request({ url: BASE + '/publish/' + id, method: 'post' })
}

// 撤回
export function withdrawNotice(id) {
  return request({ url: BASE + '/withdraw/' + id, method: 'post' })
}

// 导出（返回 blob）
export function exportNotice(query) {
  return request({ url: BASE + '/export', method: 'post', data: query, responseType: 'blob', timeout: 120000 })
}

// ==================== 公告类型管理（字典 citms_notice_type） ====================

// 类型列表
export function listNoticeType() {
  return request({ url: BASE + '/type/list', method: 'get' })
}

// 富文本预览清洗（P11-3/P2-10）：前端不再用正则清洗，统一交服务端 Jsoup 白名单处理
export function previewNotice(content) {
  return request({
    url: BASE + '/preview',
    method: 'post',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    data: 'content=' + encodeURIComponent(content || '')
  })
}

// 新增类型
export function addNoticeType(data) {
  return request({ url: BASE + '/type/add', method: 'post', data })
}

// 修改类型
export function editNoticeType(data) {
  return request({ url: BASE + '/type/edit', method: 'post', data })
}

// 删除类型
export function removeNoticeType(dictCode) {
  return request({ url: BASE + '/type/remove', method: 'post', data: { dictCode } })
}
