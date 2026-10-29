import request from '@/utils/request'

// 审核记录列表
export function listAudit(params) {
  return request({ url: '/citms/audit/list', method: 'get', params })
}

// 详情
export function getAudit(id) {
  return request({ url: '/citms/audit/' + id, method: 'get' })
}

// 新增
export function addAudit(data) {
  return request({ url: '/citms/audit/add', method: 'post', data })
}

// 编辑
export function editAudit(data) {
  return request({ url: '/citms/audit/edit', method: 'post', data })
}

// 删除（逻辑删除，仅未审批通过可删）
export function removeAudit(ids) {
  return request({ url: '/citms/audit/remove', method: 'post', data: { ids } })
}

// 提交：DRAFT -> PENDING
export function submitAudit(id) {
  return request({ url: '/citms/audit/submit/' + id, method: 'post' })
}

// R-08/R-09: 原子化 add+submit（业务页「提交审核」专用）
export function addAndSubmitAudit(data) {
  return request({ url: '/citms/audit/addAndSubmit', method: 'post', data })
}

// 审核通过：PENDING -> APPROVED
export function passAudit(id) {
  return request({ url: '/citms/audit/pass/' + id, method: 'post' })
}

// 审核驳回：PENDING -> REJECTED（opinion 须≥10字）
export function rejectAudit(id, opinion) {
  return request({ url: '/citms/audit/reject/' + id, method: 'post', data: { opinion } })
}

// 导出
export function exportAudit(params) {
  return request({ url: '/citms/audit/export', method: 'post', data: params, responseType: 'blob', timeout: 120000 })
}

// 取某业务类型可参与审核比对的字段清单（用于动态渲染「填写新值」表单）
export function getAuditFields(businessType) {
  return request({ url: '/citms/audit/fields', method: 'get', params: { businessType } })
}

// 取某次审核的逐字段变更明细（前后值），供 ChangeCompare 对比展示
export function getChangeDetails(auditId) {
  return request({ url: '/citms/audit/changes/' + auditId, method: 'get' })
}
