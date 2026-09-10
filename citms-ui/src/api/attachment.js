import request from '@/utils/request'
import axios from 'axios'
import { API_BASE } from '@/config/constants'

const BASE = '/citms/attachment'

// 列表（按 businessType + businessId 过滤，带数据权限）
export function listAttachment(query) {
  return request({ url: BASE + '/list', method: 'get', params: query })
}

// 登记附件元数据（文件已由 uploadFile 落盘，此处仅存关联）
export function addAttachment(data) {
  return request({ url: BASE + '/add', method: 'post', data })
}

// 删除（逻辑删除，ids 逗号分隔）
export function removeAttachment(ids) {
  return request({ url: BASE + '/remove', method: 'post', data: { ids } })
}

// 文件落盘：复用 RuoYi /common/upload（multipart/form-data）
// 返回完整 AjaxResult: { url, fileName, newFileName, originalFilename }
export function uploadFile(file) {
  const formData = new FormData()
  formData.append('file', file)
  return axios({
    baseURL: API_BASE,
    url: '/common/upload',
    method: 'post',
    data: formData,
    withCredentials: true
  })
}
